# Job API Reference

Base URL: `/api/v1/jobs`

---

## Public / User endpoints

| Method | Endpoint | Status | Auth | Description |
|--------|----------|--------|------|-------------|
| GET | `/` | 200 | optional | 공고 검색. Query: `keyword, country, roleCategory, employmentType, remoteType, experienceLevel, source, skill, size, cursor, semantic` |
| GET | `/{jobId}` | 200 | optional | 공고 상세 |
| POST | `/{jobId}/apply-click` | 200 | USER | 지원 링크 클릭 기록. 응답: `{jobId, applyUrl}` |
| POST | `/{jobId}/save` | 201 | USER | 공고 저장 |
| DELETE | `/{jobId}/save` | 204 | USER | 공고 저장 취소 |
| GET | `/saved` | 200 | USER | 저장된 공고 목록 (커서). Query: `cursor, size` |
| GET | `/{jobId}/similar` | 200 | optional | 유사 공고 (벡터 검색). Query: `size` |

### Semantic search

`GET /?keyword=...&semantic=true` — beanllm embedding → MongoDB `$vectorSearch`.
Falls back to text search if embedding fails.

---

## Admin endpoints (`ROLE_ADMIN` required)

| Method | Endpoint | Status | Description |
|--------|----------|--------|-------------|
| GET | `/admin` | 200 | 공고 목록 (커서). Query: `status, source, cursor, size` |
| POST | `/` | 201 | 공고 직접 등록. Body: `{title, companyName, description, applyUrl, roleCategory, country, remoteType, employmentType, experienceLevel}` |
| PATCH | `/{jobId}/status` | 200 | 상태 변경. Body: `{status: ACTIVE\|EXPIRED\|PENDING}` |

---

## Cursor pagination

All list endpoints use opaque base64 cursors:

```json
{
  "items": [...],
  "nextCursor": "eyJpZCI6Ijc4OWFiYyJ9",
  "hasNext": true
}
```

Pass `cursor` from the previous response to fetch the next page.

---

> Full flow documentation: [wiki/backend/job.md](../../../wiki/backend/job.md)
