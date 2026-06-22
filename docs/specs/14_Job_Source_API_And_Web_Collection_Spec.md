# CareerOS Job Source API and Web Collection Specification v1.0

This document defines exactly where CareerOS collects job postings from, how each source is accessed, what is allowed for MVP, and what is deferred.

This spec is based on official source documentation checked on 2026-06-17.

## 1. Collection Strategy

CareerOS collects jobs through three tiers.

```text
Tier 1: Official public or partner API
Tier 2: Structured company job board endpoints
Tier 3: Web crawling, only after legal and robots/ToS review
```

MVP uses Tier 1 and safe structured endpoints only.

CareerOS must not rely on scraping LinkedIn, JobKorea, Wanted, or JobPlanet in MVP.

## 2. Source Priority Matrix

| Source | MVP | Access Type | Auth | Risk | Decision |
|---|---:|---|---|---|---|
| Greenhouse | Yes | Public Job Board API | GET no auth | Low | Implement first |
| Lever | Yes, if API key or public board route confirmed | API | Basic Auth for official API | Medium | Implement after Greenhouse |
| Ashby | Yes, if API key available | API | Basic Auth, jobsRead | Medium | Implement listedOnly only |
| Saramin | Yes, if approved | Official API | access-key | Low-Medium | Implement for Korea |
| LinkedIn | No | Partner-only | OAuth/partner approval | High | Do not crawl |
| Wanted | No | Unclear/limited | Unknown | Medium-High | Defer |
| JobKorea | No | Unclear | Unknown | Medium-High | Defer |
| JobPlanet | No | Unclear | Unknown | Medium-High | Defer |
| Indeed | No | Restricted/changed | Unknown | High | Defer |

## 3. Collector Architecture

```text
JobCollectionScheduler
  -> JobCollectionService
  -> List<JobCollector>
  -> Source-specific collector
  -> RawJobRepository.upsert()
  -> RawJobCollectedEvent
  -> JobNormalizer
```

Interface:

```java
public interface JobCollector {
    JobSource source();
    boolean supports(JobSource source);
    CollectionResult collect(JobCollectionRequest request);
}
```

Request:

```java
public record JobCollectionRequest(
    JobSource source,
    boolean force,
    Instant updatedAfter,
    int pageSize
) {}
```

Result:

```java
public record CollectionResult(
    JobSource source,
    List<RawJobPayload> payloads,
    int successCount,
    int failedCount,
    List<String> warnings
) {}
```

Raw payload:

```java
public record RawJobPayload(
    JobSource source,
    String sourceJobId,
    String sourceUrl,
    String applyUrl,
    String contentHash,
    Map<String, Object> payload,
    Instant collectedAt
) {}
```

## 4. Greenhouse Collector

### Status

MVP source: Yes.

### Official Access

Greenhouse Job Board API exposes public GET endpoints for published job board data. Greenhouse documentation states Job Board data is publicly available and GET endpoints do not require authentication.

### Endpoint

List jobs:

```http
GET https://boards-api.greenhouse.io/v1/boards/{board_token}/jobs?content=true
```

Retrieve job:

```http
GET https://boards-api.greenhouse.io/v1/boards/{board_token}/jobs/{job_id}
```

Optional useful query params:

```text
content=true
questions=true
pay_transparency=true
```

### Required Seed Data

CareerOS needs a seed table:

```json
{
  "source": "GREENHOUSE",
  "companyName": "Example",
  "boardToken": "example",
  "enabled": true,
  "countryHint": "US"
}
```

### Source ID

```text
sourceJobId = greenhouse:{board_token}:{job.id}
```

### Field Mapping

| Greenhouse | RawJob / Job |
|---|---|
| id | sourceJobId |
| title | title |
| updated_at | sourceUpdatedAt |
| location.name | locationRaw |
| absolute_url | sourceUrl/applyUrl |
| content | descriptionHtml |
| departments | departmentRaw |
| offices | officeRaw |
| metadata | sourceMetadata |
| pay_input_ranges | salaryRaw |

### Freshness

Greenhouse returns `updated_at`.

Strategy:

- Collect all jobs per board initially.
- Later use `updated_at` to skip unchanged content.
- Mark missing jobs expired after 3 consecutive board runs where they disappear.

### Error Handling

- 404 board: disable board and create warning.
- 429: retry with backoff.
- Invalid payload: store collection warning, continue.

## 5. Lever Collector

### Status

MVP source: Conditional.

Use if:

- API key is available, or
- public company postings route is confirmed during implementation and ToS review passes.

### Official API

Lever API root:

```http
https://api.lever.co/v1
```

Official API requires authentication. Lever documentation states all requests must be authenticated and API keys use Basic Auth.

### Endpoint

Official postings list:

```http
GET https://api.lever.co/v1/postings
Authorization: Basic base64(API_KEY:)
```

Useful filters:

```text
updated_at_start
updated_at_end
```

### Source ID

```text
sourceJobId = lever:{posting.id}
```

### Field Mapping

| Lever | RawJob / Job |
|---|---|
| id | sourceJobId |
| text | title |
| categories.location | locationRaw |
| categories.team | departmentRaw |
| categories.commitment | employmentTypeRaw |
| hostedUrl / applyUrl | sourceUrl/applyUrl |
| content / lists | descriptionHtml |
| createdAt | postedAt |
| updatedAt | sourceUpdatedAt |

### Freshness

- Use `updated_at_start` for incremental collection where possible.
- Store last successful run timestamp per source.

### Error Handling

- 401/403: mark source credentials invalid.
- 429: retry with provider backoff.
- Closed postings should become expired if status is not active or missing from repeated runs.

## 6. Ashby Collector

### Status

MVP source: Conditional.

Use if Ashby API key with `jobsRead` permission is available.

### Official Endpoint

```http
POST https://api.ashbyhq.com/jobPosting.list
Authorization: Basic base64(API_KEY:)
Content-Type: application/json
```

Official documentation states the endpoint lists published job postings and requires `jobsRead` permission.

### Request Body

For public job display, CareerOS must set:

```json
{
  "listedOnly": true,
  "includeUnpublishedJobPostings": false
}
```

Optional filters:

```json
{
  "location": "string",
  "department": "string",
  "jobBoardId": "uuid"
}
```

Important rule:

- Ashby docs note that unlisted job postings should not be displayed publicly. CareerOS must always use `listedOnly=true` for public-facing collection.

### Source ID

```text
sourceJobId = ashby:{jobPosting.id}
```

### Field Mapping

Implementation must inspect actual response shape during API integration and document exact mapping in `wiki/backend/collector.md`.

Required normalized outputs:

- title
- company
- department
- location
- description
- sourceUrl
- applyUrl
- employmentType

### Error Handling

- Missing `jobsRead`: disable source and raise configuration error.
- Unlisted jobs returned despite configuration: drop before saving public Job.
- API key missing: collector is disabled.

## 7. Saramin Collector

### Status

MVP source: Yes, if API application is approved.

### Official Endpoint

```http
GET https://oapi.saramin.co.kr/job-search
Accept: application/json
```

Required parameter:

```text
access-key
```

### Useful Parameters

```text
keywords
loc_cd
loc_mcd
loc_bcd
ind_cd
job_mid_cd
job_cd
job_type
edu_lv
fields
published
published_min
published_max
updated
updated_min
updated_max
deadline
start
count
sort
```

Pagination:

```text
start = zero-based page number
count = result count, max 110
```

Recommended MVP query:

```http
GET /job-search?access-key={KEY}&job_mid_cd=22&fields=posting-date,expiration-date,keyword-code,count&start=0&count=110&sort=ud
```

`job_mid_cd=22` should be verified against current Saramin job code table before implementation. The collector must not hardcode it without seed config.

### Source ID

```text
sourceJobId = saramin:{job.id}
```

### Field Mapping

| Saramin | RawJob / Job |
|---|---|
| id | sourceJobId |
| url | sourceUrl/applyUrl |
| active | active status |
| company.detail.name | company.name |
| position.title | title |
| position.location | locationRaw |
| position.job-type | employmentTypeRaw |
| position.industry | industryRaw |
| position.job-mid-code | roleCategoryRaw |
| position.job-code | jobCodeRaw |
| position.experience-level | experienceLevelRaw |
| position.required-education-level | educationRaw |
| keyword | keywordRaw |
| salary | salaryRaw |
| posting-date | postedAt |
| modification-timestamp | sourceUpdatedAt |
| expiration-date | expiresAt |

### Error Codes

Saramin error response includes:

```text
1  access-key missing
2  invalid access-key
3  invalid request param
4  daily request limit exceeded
99 generic error
```

Mapping:

| Saramin Code | CareerOS Error |
|---|---|
| 1 | SOURCE_AUTH_MISSING |
| 2 | SOURCE_AUTH_INVALID |
| 3 | SOURCE_INVALID_REQUEST |
| 4 | SOURCE_RATE_LIMITED |
| 99 | SOURCE_EXTERNAL_ERROR |

### Freshness

- Use `updated_min` or `updated` when possible.
- Use `active=0` to mark expired.
- Use expiration timestamp/date.

## 8. LinkedIn Policy

### Status

MVP source: No.

Reason:

- LinkedIn Job Posting API is restricted to approved partners.
- Official documentation says LinkedIn is not accepting new partnerships for Job Posting API and access requires approval/API agreement.
- The API is for posting/distribution, not open public search aggregation.

Decision:

- Do not crawl LinkedIn.
- Do not scrape LinkedIn job pages.
- Allow user-provided LinkedIn profile URL as candidate input only in a later phase, after policy review.

## 9. Wanted, JobKorea, JobPlanet, Indeed

### Status

MVP source: No.

Reason:

- API availability or terms require additional verification.
- Web crawling may violate platform policy or create maintenance risk.

Decision:

- Track as candidate future sources.
- Add only after source-specific legal/ToS review.
- Prefer official APIs or partner feeds.

## 10. Web Crawling Policy

CareerOS must not treat crawling as the default.

Before enabling a web crawler:

```text
[ ] Official API unavailable or insufficient
[ ] robots.txt checked
[ ] Terms of service checked
[ ] Rate limits defined
[ ] User agent defined
[ ] HTML selector volatility assessed
[ ] Legal risk accepted by owner
[ ] Source-specific wiki page added
[ ] Kill switch added
```

Crawler requirements:

- Source-specific rate limit.
- Backoff on 429/403/5xx.
- Respect robots.txt where applicable.
- Store only job data required for service.
- Never bypass login, paywall, bot protection, or technical restrictions.
- Prefer source URL links over copied full page content when possible.

## 11. Source Configuration Model

### job_sources

```json
{
  "source": "GREENHOUSE",
  "enabled": true,
  "accessType": "PUBLIC_API",
  "baseUrl": "https://boards-api.greenhouse.io/v1",
  "authType": "NONE",
  "rateLimitPerMinute": 60,
  "lastSuccessfulRunAt": "2026-06-17T13:00:00",
  "config": {
    "boardToken": "example"
  }
}
```

### source_company_boards

```json
{
  "source": "GREENHOUSE",
  "companyName": "Example",
  "boardToken": "example",
  "countryHint": "US",
  "enabled": true,
  "lastSeenAt": "2026-06-17T13:00:00"
}
```

## 12. Collector Class Blueprint

```text
domain/collector/service/JobCollector.java
domain/collector/service/GreenhouseCollector.java
domain/collector/service/LeverCollector.java
domain/collector/service/AshbyCollector.java
domain/collector/service/SaraminCollector.java
domain/collector/service/JobCollectionService.java
domain/collector/service/JobCollectionServiceImpl.java
domain/collector/scheduler/JobCollectionScheduler.java
domain/collector/entity/JobSource.java
domain/collector/entity/JobSourceConfig.java
domain/collector/entity/CollectionRun.java
domain/collector/repository/JobSourceConfigRepository.java
domain/collector/repository/CollectionRunRepository.java
domain/collector/client/GreenhouseClient.java
domain/collector/client/LeverClient.java
domain/collector/client/AshbyClient.java
domain/collector/client/SaraminClient.java
```

## 13. Normalization Boundary

Collectors do not normalize.

Collectors only:

- Fetch source data.
- Wrap raw payload.
- Set source identifiers.
- Calculate content hash.
- Save raw job.

Normalization happens in:

```text
domain/job/service/JobNormalizer
```

### JobNormalizationValidator — Required Field Policy

`JobNormalizationValidator` enforces these rules after AI normalization:

| Field | Rule |
|---|---|
| `title` | required — if null, mark `NEEDS_REVIEW` |
| `company.name` | required — if null, mark `NEEDS_REVIEW` |
| `sourceUrl` | required — always present (set by collector) |
| `roleCategory` | required — if null/UNKNOWN after AI, mark `NEEDS_REVIEW` |
| `description` | must be ≥ 50 chars — if shorter, mark `NEEDS_REVIEW` |
| `requiredSkills` | nullable — empty list is valid |
| `applyUrl` | nullable — missing → `canApply = false` |
| `country` | nullable — UNKNOWN is valid |
| `employmentType` | nullable — UNKNOWN is valid |
| `remoteType` | nullable — UNKNOWN is valid |
| `experienceLevel` | nullable — UNKNOWN is valid |

Unrecognized field values must use `UNKNOWN` (never null for enum fields).

### Rate Limit Retry Policy

When any source returns HTTP 429 or a source-specific rate limit error:

1. Read `Retry-After` header if present — wait that many seconds.
2. If no `Retry-After`: use exponential backoff starting at 5s, max 60s, max 3 retries.
3. On jitter: add random 0–5s to avoid thundering herd.
4. If retries exhausted: mark `CollectionRun(status=PARTIAL_SUCCESS)` for that source page/batch.

### Saramin Korean Field Mapping

| Saramin field | Raw value example | CareerOS mapping |
|---|---|---|
| `position.location` | `서울 강남구` | `locationRaw` (raw string, country = `KR`) |
| `position.job-type` | `정규직` | `FULL_TIME` |
| `position.job-type` | `계약직` | `CONTRACT` |
| `position.job-type` | `인턴` | `INTERNSHIP` |
| `position.job-type` | `아르바이트` | `PART_TIME` |
| `position.experience.code` | `1` | `ENTRY_LEVEL` |
| `position.experience.code` | `2` | `MID_LEVEL` |
| `position.experience.code` | `3` | `SENIOR_LEVEL` |
| unknown | any other | `UNKNOWN` |

All Korean-language text (title, description) must be stored UTF-8. Do not transliterate or translate in MVP.

This keeps source integration separate from business normalization.

## 14. MVP Implementation Order

1. Greenhouse collector.
2. Saramin collector if access-key approved.
3. Lever collector if API key or public route approved.
4. Ashby collector if API key with jobsRead approved.
5. Deferred source review for Wanted/JobKorea/JobPlanet/LinkedIn/Indeed.
