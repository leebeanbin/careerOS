# Job API Reference

🌐 **English** | [한국어](./job.ko.md)

Base URL: `/api/v1/jobs`

---

## Public & User Endpoints

| Method | Endpoint | Status | Auth | Description |
|--------|----------|--------|------|-------------|
| GET | `/` | 200 | Optional | Search job listings. Query: `keyword, country, roleCategory, employmentType, remoteType, experienceLevel, source, skill, size, cursor, semantic` |
| GET | `/{jobId}` | 200 | Optional | Get details of a specific job listing |
| POST | `/{jobId}/apply-click` | 200 | USER | Log apply-button click event. Response: `{jobId, applyUrl}` |
| POST | `/{jobId}/save` | 201 | USER | Bookmarks/save job listing |
| DELETE | `/{jobId}/save` | 204 | USER | Unsave job listing |
| GET | `/saved` | 200 | USER | List saved job listings (cursor-paginated). Query: `cursor, size` |
| GET | `/{jobId}/similar` | 200 | Optional | Retrieve similar job listings (semantic search). Query: `size` |

### Semantic Search

`GET /?keyword=...&semantic=true` — Uses beanllm embedding mapping to MongoDB `$vectorSearch`.
Automatically falls back to default SQL-like text index search if embedding extraction fails.

---

## Admin Endpoints (`ROLE_ADMIN` required)

| Method | Endpoint | Status | Description |
|--------|----------|--------|-------------|
| GET | `/admin` | 200 | List all jobs for admin (cursor-paginated). Query: `status, source, cursor, size` |
| POST | `/` | 201 | Directly register a new job listing. Body: `{title, companyName, description, applyUrl, roleCategory, country, remoteType, employmentType, experienceLevel}` |
| PATCH | `/{jobId}/status` | 200 | Change job status. Body: `{status: ACTIVE\|EXPIRED\|PENDING}` |

---

## Cursor Pagination

All listing endpoints return opaque base64-encoded cursors:

```json
{
  "items": [...],
  "nextCursor": "eyJpZCI6Ijc4OWFiYyJ9",
  "hasNext": true
}
```

Pass the returned `nextCursor` value as the `cursor` query parameter to retrieve the next page of results.

---

[◀ Previous (GitHub API Reference)](github.md) | [Next (Matching API Reference) ▶](match.md)
