# Collector Domain

## Purpose

Collect jobs from external sources.

This follows the `openFinance` SMS parser strategy pattern.

## Interface

```java
public interface JobCollector {
    JobSource source();
    boolean supports(JobSource source);
    CollectionResult collect(JobCollectionRequest request);
}
```

`CollectionResult` wraps `List<RawJobPayload>` with `successCount`, `failedCount`, and `warnings`.
See `docs/specs/14_Job_Source_API_And_Web_Collection_Spec.md` section 3 for the full record definition.

## Implementations

| Collector | Auth | Rate limit | MVP |
|---|---|---|---|
| GreenhouseCollector | None (public board API) | Low risk | Yes |
| LeverCollector | Basic Auth with API key | Low risk | Yes |
| AshbyCollector | Basic Auth with `jobsRead` scope | Medium risk | Conditional |
| SaraminCollector | `access-key` header | Daily limit (API plan) | Yes if key provided |

### Greenhouse

- Endpoint: company board job list via public board token.
- Always set `status=active` filter.
- Collect: jobId, title, location, department, absoluteUrl, updatedAt, content body.
- Store board token per company in `JobSourceConfig` seed data.

### Lever

- Endpoint: company-specific postings endpoint.
- Auth: Basic Auth with API key (key = username, password empty).
- Collect: postingId, text, categories, location, commitment, team, applyUrl.
- Normalize: `commitment` → `EmploymentType`.

### Ashby

- Auth: Basic Auth with API key + `jobsRead` scope.
- Always set `listedOnly=true` to exclude unlisted roles.
- Endpoint availability varies per company board configuration — catch 404 gracefully.

### Saramin

- Auth: `access-key` header (official API).
- Rate limit: daily quota per API plan — track usage in `CollectionRun`.
- Error codes 1–4 (parameter error) → `INVALID_REQUEST` DomainException, no retry.
- Error code 99 (server error) → `EXTERNAL_API_FAILED`, retry once.
- Collect: jobId, company, title, region, jobType, experience, closeDate, url.
- Korean language → ensure UTF-8 encoding throughout.

## Rules

- One source failure must not stop other sources.
- Save raw payload before normalization.
- Collection runs are recorded in `CollectionRun` entity.
- Deduplication: upsert by `source + sourceJobId`; skip normalization if `contentHash` unchanged.
- Use `@DistributedLock(key = "'lock:collector:' + #source")` per source.
- Schedule: Greenhouse/Lever/Ashby every 30 min; Saramin every 60 min.
