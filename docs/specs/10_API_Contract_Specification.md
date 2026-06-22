# CareerOS API Contract Specification v1.0

This document defines concrete API contracts for backend implementation.

## Standard Response Format

**Canonical format — see `docs/specs/16_Security_And_JWT_Spec.md` section 1 for the full `ApiResponse<T>` definition.**

**Success:**

```json
{
  "status": "SUCCESS",
  "code": "S000",
  "message": "요청이 처리되었습니다.",
  "data": { },
  "traceId": "trace_abc123"
}
```

**Error:**

```json
{
  "status": "ERROR",
  "code": "JOB_NOT_FOUND",
  "message": "존재하지 않는 공고입니다.",
  "data": null,
  "traceId": "trace_abc123"
}
```

> **IMPORTANT:** Response examples in sections 1–7 below show only the **`data` field content** for readability. The actual HTTP response always wraps it in `ApiResponse<T>` above.  
> Examples that still show `{success: true, message, data}` are **DEPRECATED drafts** — ignore the wrapper, read only the `data` field contents.  
> Do not add `timestamp` or `details` fields — those belong to older drafts only.

## 1. Authentication

### POST /api/v1/auth/signup

Request:

```json
{
  "email": "user@example.com",
  "password": "password1234",
  "name": "Jake"
}
```

Response `data` field (wrapped in `ApiResponse<T>` — see spec 16 section 1):

```json
{
  "userId": 1,
  "email": "user@example.com",
  "name": "Jake"
}
```

> NOTE: The wrapper shown below (`{success, message, data}`) is a **deprecated draft** — the actual HTTP response uses `ApiResponse<T>` with `{status, code, message, data, traceId}`.

### POST /api/v1/auth/login

Request:

```json
{
  "email": "user@example.com",
  "password": "password1234"
}
```

Response `data` field (wrapped in `ApiResponse<T>`):

```json
{
  "userId": 1,
  "name": "Jake",
  "accessToken": "eyJhbGci..."
}
```

Token delivery:

- Access token in response body `data.accessToken`.
- Refresh token in `HttpOnly; Secure; SameSite=Strict` cookie named `refreshToken`.
- See `docs/specs/16_Security_And_JWT_Spec.md` for full JWT lifecycle.

### POST /api/v1/auth/reissue

Request: no body — reads `refreshToken` from HttpOnly cookie.

Response data:

```json
{
  "accessToken": "new_access_token"
}
```

New refreshToken is set in HttpOnly cookie (rotation). See spec 16 for full lifecycle.

### POST /api/v1/auth/logout

Request: no body.

Response data:

```json
null
```

Deletes both Redis keys, clears refreshToken cookie.

## 1-B. User API

### GET /api/v1/users/me

Response data:

```json
{
  "userId": 1,
  "email": "user@example.com",
  "name": "Jake",
  "status": "ACTIVE",
  "createdAt": "2026-06-17T13:00:00"
}
```

### PATCH /api/v1/users/me

Request:

```json
{
  "name": "Jake Lee"
}
```

Response data:

```json
{
  "userId": 1,
  "name": "Jake Lee"
}
```

### DELETE /api/v1/users/me

Response data: `null`

Soft-deletes the account (status → DEACTIVATED). Irreversible without admin intervention.

## 2. Resume API

### POST /api/v1/resumes

Upload resume PDF.

Request:

```text
multipart/form-data
file: resume.pdf
```

Response data (wrapped in `ApiResponse<T>` — see spec 16 section 1):

```json
{
  "resumeId": "resume_001",
  "status": "UPLOADED",
  "analysisQueued": true
}
```

Error cases:

| Case | ErrorCode |
|---|---|
| file missing | INVALID_REQUEST (E001) |
| not PDF | INVALID_RESUME_FORMAT (C004) |
| size > 10MB | RESUME_TOO_LARGE (C005) |
| storage failed | FILE_STORAGE_FAILED (C006) |

### GET /api/v1/resumes

Response data (wrapped in `ApiResponse<T>`):

```json
{
  "items": [
    {
      "resumeId": "resume_001",
      "fileName": "resume.pdf",
      "status": "ANALYZED",
      "active": true,
      "createdAt": "2026-06-17T13:00:00"
    }
  ]
}
```

> NOTE: This endpoint returns the full list without cursor pagination (a user's resumes are bounded in practice — maximum ~10).

### GET /api/v1/resumes/{resumeId}

Response data (wrapped in `ApiResponse<T>`):

```json
{
  "resumeId": "resume_001",
  "fileName": "resume.pdf",
  "status": "ANALYZED",
  "active": false,
  "fileSizeBytes": 524288,
  "textExtractionStatus": "SUCCESS",
  "analysisStatus": "SUCCESS",
  "createdAt": "2026-06-17T13:00:00",
  "updatedAt": "2026-06-17T13:00:00"
}
```

### GET /api/v1/resumes/{resumeId}/analysis

Response data (wrapped in `ApiResponse<T>`):

```json
{
  "resumeId": "resume_001",
  "status": "ANALYZED",
  "contact": {},
  "skills": [],
  "projects": [],
  "experience": [],
  "education": [],
  "warnings": []
}
```

### PATCH /api/v1/resumes/{resumeId}/active

Set a resume as the active version for Candidate Graph generation (US-003).

Only resumes with status `ANALYZED` can be set as active.

Response data:

```json
{
  "resumeId": "resume_001",
  "active": true
}
```

Error cases:

| Case | ErrorCode |
|---|---|
| Resume not found | RESUME_NOT_FOUND (C002) |
| Resume not in ANALYZED status | INVALID_RESUME_STATUS (C003) |

### DELETE /api/v1/resumes/{resumeId}

Response data: `null`

Error cases:

| Case | ErrorCode |
|---|---|
| Resume not found | RESUME_NOT_FOUND (C002) |
| Deleting active resume with no other source | CANDIDATE_GRAPH_SOURCE_REQUIRED (C007) |

## 3. Candidate API

### GET /api/v1/candidates/me/graph

Response data (wrapped in `ApiResponse<T>`):

```json
{
  "candidateGraphId": "graph_003",
  "version": 3,
  "status": "READY",
  "skills": [
    {
      "skillId": "skill_spring_boot",
      "name": "Spring Boot",
      "domain": "Backend",
      "category": "Framework",
      "confidence": 0.94,
      "evidenceStrength": "STRONG",
      "evidenceCount": 7,
      "sources": ["RESUME", "GITHUB"],
      "lastSeenAt": "2026-06-17T13:00:00+09:00"
    }
  ],
  "projects": [],
  "preferences": {}
}
```

### PATCH /api/v1/candidates/me/preferences

Request:

```json
{
  "countries": ["KR", "US", "SG"],
  "employmentTypes": ["INTERNSHIP", "FULL_TIME"],
  "remoteTypes": ["REMOTE", "HYBRID"],
  "roleCategories": ["BACKEND_ENGINEER", "CLOUD_ENGINEER"]
}
```

Response data (wrapped in `ApiResponse<T>`):

```json
{
  "countries": ["KR", "US", "SG"],
  "employmentTypes": ["INTERNSHIP", "FULL_TIME"],
  "remoteTypes": ["REMOTE", "HYBRID"],
  "roleCategories": ["BACKEND_ENGINEER", "CLOUD_ENGINEER"],
  "updatedAt": "2026-06-17T13:00:00"
}
```

## 4. GitHub API

### POST /api/v1/github/connect

OAuth request:

```json
{
  "mode": "OAUTH",
  "code": "github_oauth_code"
}
```

Public username request:

```json
{
  "mode": "PUBLIC_USERNAME",
  "username": "octocat"
}
```

Response data (wrapped in `ApiResponse<T>`):

```json
{
  "githubProfileId": "github_profile_001",
  "username": "octocat",
  "connectedByOAuth": true
}
```

### POST /api/v1/github/sync

Request:

```json
{
  "force": false
}
```

Response data (wrapped in `ApiResponse<T>`):

```json
{
  "syncId": "github_sync_001",
  "status": "QUEUED"
}
```

### GET /api/v1/github/repositories

Response data (wrapped in `ApiResponse<T>`):

```json
{
  "items": [
    {
      "repositoryId": "repo_001",
      "name": "travel-mate",
      "fullName": "octocat/travel-mate",
      "included": true,
      "analysisStatus": "ANALYZED",
      "skills": ["Spring Boot", "Redis", "Docker"]
    }
  ]
}
```

> NOTE: This endpoint returns the full list without cursor pagination (repositories per user are bounded in practice).

### PATCH /api/v1/github/repositories/{repositoryId}

Manually include or exclude a repository from analysis.

Request:

```json
{
  "included": false
}
```

Response data:

```json
{
  "repositoryId": "repo_001",
  "included": false
}
```

### GET /api/v1/github/sync/{syncId}

Poll the result of a previously queued GitHub sync (US-011).

The `syncId` is returned by `POST /api/v1/github/sync`.

Response data:

```json
{
  "syncId": "github_sync_001",
  "status": "COMPLETED",
  "analyzedCount": 12,
  "skippedCount": 3,
  "failedCount": 0,
  "excludedCount": 1,
  "startedAt": "2026-06-17T13:00:00",
  "completedAt": "2026-06-17T13:02:30"
}
```

`status` values: `QUEUED`, `IN_PROGRESS`, `COMPLETED`, `FAILED`.

Error cases:

| Case | ErrorCode |
|---|---|
| syncId not found | GITHUB_SYNC_NOT_FOUND (G002) |
| syncId belongs to another user | FORBIDDEN (E003) |

### DELETE /api/v1/github

Disconnect the authenticated user's GitHub connection (US-010).

Removes OAuth token and disables future sync. Previously generated evidence is retained until the user explicitly requests deletion of their Candidate Graph data.

Response data: `null`

Error cases:

| Case | ErrorCode |
|---|---|
| GitHub not connected | GITHUB_NOT_CONNECTED (G001) |

## 5. Job API

### GET /api/v1/jobs

Query:

```text
keyword
country
roleCategory
employmentType
remoteType
experienceLevel
source
skill
size
cursor
sort
```

Response data (wrapped in `ApiResponse<T>`):

```json
{
  "items": [
    {
      "jobId": "job_001",
      "title": "Backend Engineer",
      "companyName": "Example Inc.",
      "country": "US",
      "remoteType": "REMOTE",
      "employmentType": "FULL_TIME",
      "source": "GREENHOUSE",
      "matchScore": 87,
      "hasApplyLink": true,
      "postedAt": "2026-06-17T13:00:00"
    }
  ],
  "nextCursor": "eyJsYXN0SWQiOiJqb2JfMDAxIiwibGFzdFNjb3JlIjo4Ny41LCJkaXJlY3Rpb24iOiJORVhUIn0",
  "hasNext": true
}
```

### GET /api/v1/jobs/{jobId}

Response data (wrapped in `ApiResponse<T>`):

```json
{
  "jobId": "job_001",
  "title": "Backend Engineer",
  "company": {
    "name": "Example Inc."
  },
  "description": "string",
  "country": "US",
  "remoteType": "REMOTE",
  "employmentType": "FULL_TIME",
  "experienceLevel": "JUNIOR",
  "roleCategory": "BACKEND_ENGINEER",
  "source": "GREENHOUSE",
  "requiredSkills": [],
  "preferredSkills": [],
  "applyUrl": "https://example.com/apply",
  "match": {
    "score": 87,
    "matchedSkills": [],
    "missingSkills": [],
    "explanation": "string"
  }
}
```

### POST /api/v1/jobs/{jobId}/apply-click

Response data (wrapped in `ApiResponse<T>`):

```json
{
  "jobId": "job_001",
  "applyUrl": "https://example.com/apply"
}
```

## 6. Match API

### GET /api/v1/matches

Cursor-paginated list, ordered by score descending.

Response data (wrapped in `ApiResponse<T>`):

```json
{
  "items": [
    {
      "matchId": "match_001",
      "jobId": "job_001",
      "score": 87,
      "status": "STRONG_MATCH",
      "calculatedAt": "2026-06-17T13:00:00"
    }
  ],
  "nextCursor": null,
  "hasNext": false
}
```

### GET /api/v1/matches/jobs/{jobId}

Response data (wrapped in `ApiResponse<T>`):

```json
{
  "matchId": "match_001",
  "jobId": "job_001",
  "score": 87,
  "status": "STRONG_MATCH",
  "scoreBreakdown": {
    "skill": 0.82,
    "evidence": 0.76,
    "role": 0.9,
    "preference": 0.95,
    "freshness": 0.8
  },
  "matchedSkills": [],
  "missingSkills": [],
  "explanation": "string",
  "stale": false
}
```

## 7. Advisor API

### GET /api/v1/advisor/dashboard

Response data (wrapped in `ApiResponse<T>`):

```json
{
  "candidateGraphStatus": "READY",
  "headline": "Backend Engineer 포지션에 가장 강합니다.",
  "summary": "string",
  "newJobsFound": 42,
  "strongMatches": 7,
  "applyNow": 3,
  "topRecommendations": [],
  "skillGaps": [],
  "nextActions": []
}
```

### GET /api/v1/advisor/reports

List advisor reports for the authenticated user (spec 01 section 14 — Advisor Report screen).

Cursor-paginated, newest first.

Response data:

```json
{
  "items": [
    {
      "reportId": "advisor_report_001",
      "status": "COMPLETED",
      "generatedAt": "2026-06-17T13:00:00",
      "candidateGraphVersion": 3
    }
  ],
  "nextCursor": null,
  "hasNext": false
}
```

### POST /api/v1/advisor/reports

Trigger async advisor report generation.

Response data:

```json
{
  "reportId": "advisor_report_001",
  "status": "QUEUED"
}
```

### GET /api/v1/advisor/reports/{reportId}

Retrieve a completed advisor report.

Response data:

```json
{
  "reportId": "advisor_report_001",
  "status": "COMPLETED",
  "generatedAt": "2026-06-17T13:00:00",
  "candidateGraphVersion": 3,
  "summary": "string",
  "newJobsFound": 42,
  "strongMatches": 7,
  "applyNow": 3,
  "skillGaps": [],
  "nextActions": [],
  "marketInsights": [],
  "topRecommendations": []
}
```

Error cases:

| Case | ErrorCode |
|---|---|
| Report not found | ADVISOR_REPORT_NOT_FOUND (A001) |
| Report not yet complete | returns 200 with `status: "IN_PROGRESS"` (poll) |

## 8. Saved Job API

### POST /api/v1/jobs/{jobId}/save

Save a job to user's saved list.

Response data:

```json
{
  "jobId": "job_001",
  "savedAt": "2026-06-17T13:00:00"
}
```

Error cases:

| Case | ErrorCode |
|---|---|
| Job not found | JOB_NOT_FOUND (J001) |
| Already saved | idempotent — returns 200 with existing record's `savedAt` |

### DELETE /api/v1/jobs/{jobId}/save

Unsave a job.

Response data: `null`

### GET /api/v1/jobs/saved

List saved jobs (cursor paginated).

Response data:

```json
{
  "items": [
    {
      "jobId": "job_001",
      "title": "Backend Engineer",
      "companyName": "Example Inc.",
      "savedAt": "2026-06-17T13:00:00"
    }
  ],
  "nextCursor": null,
  "hasNext": false
}
```

## 9. Notification API

### GET /api/v1/notifications

List in-app notifications (cursor paginated).

Response data:

```json
{
  "items": [
    {
      "notificationId": "notif_001",
      "type": "STRONG_MATCH_FOUND",
      "message": "Backend Engineer 포지션에 강한 매칭이 발견되었습니다.",
      "metadata": { "jobId": "job_001" },
      "read": false,
      "createdAt": "2026-06-17T13:00:00"
    }
  ],
  "nextCursor": null,
  "hasNext": false
}
```

### PATCH /api/v1/notifications/{notificationId}/read

Mark notification as read.

Response data: `null`

## 10. Taxonomy API

### GET /api/v1/taxonomy/skills

List all skills in taxonomy.

Response data:

```json
{
  "items": [
    {
      "skillId": "skill_spring_boot",
      "name": "Spring Boot",
      "category": "BACKEND_FRAMEWORK"
    }
  ]
}
```

> NOTE: This endpoint returns the full taxonomy list without cursor pagination. Taxonomy data is static and bounded — clients are expected to load it once and cache locally.

### GET /api/v1/taxonomy/roles

List all role categories.

Response data:

```json
{
  "items": [
    {
      "roleCategoryId": "role_backend_engineer",
      "name": "Backend Engineer"
    }
  ]
}
```

> NOTE: This endpoint returns the full taxonomy list without cursor pagination. Taxonomy data is static and bounded — clients are expected to load it once and cache locally.

## 11. Internal Collector API

These endpoints are internal/admin only.

### POST /internal/api/v1/collectors/jobs/run

Request:

```json
{
  "source": "GREENHOUSE",
  "force": false
}
```

Response data:

```json
{
  "runId": "run_001",
  "source": "GREENHOUSE",
  "status": "STARTED"
}
```
