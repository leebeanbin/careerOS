# Candidate API Reference

🌐 **English** | [한국어](./candidate.ko.md)

Base URL: `/api/v1/candidates`

---

## Candidate Graph

| Method | Endpoint | Status | Auth | Description |
|--------|----------|--------|------|-------------|
| GET | `/me/graph` | 200 | USER | Get user's profile Candidate Graph (consolidated skills, experience, and preferences) |
| POST | `/me/graph/rebuild` | 202 | USER | Trigger manual rebuild of the graph. Processes asynchronously and publishes `CandidateGraphUpdatedEvent`. |

### Graph Response

```json
{
  "userId": 1,
  "version": 7,
  "skills": [
    { "name": "Python", "score": 0.92, "sources": ["RESUME", "GITHUB"] },
    { "name": "Spring Boot", "score": 0.85, "sources": ["RESUME"] }
  ],
  "careerMonths": 36,
  "educationLevel": "BACHELOR",
  "updatedAt": "2026-06-25T10:00:00Z"
}
```

### Graph Rebuild Triggers

The candidate graph is automatically rebuilt upon the following domain events:
- Resume activated (`ResumeActivatedEvent`)
- GitHub sync completed (`GithubSyncedEvent`)

---

## Candidate Preference

| Method | Endpoint | Status | Auth | Description |
|--------|----------|--------|------|-------------|
| GET | `/me/preference` | 200 | USER | Get job preferences |
| PUT | `/me/preference` | 200 | USER | Update job preferences. Body: `{countries[], remoteTypes[], employmentTypes[], salaryMin?, salaryMax?}` |

### Preference Fields

| Field | Type | Example |
|-------|------|---------|
| `countries` | `string[]` | `["KR", "US"]` |
| `remoteTypes` | `enum[]` | `["REMOTE", "HYBRID"]` |
| `employmentTypes` | `enum[]` | `["FULL_TIME"]` |
| `salaryMin` | `number` | `5000` (in units of 10,000 KRW, e.g., 50M KRW) |
| `salaryMax` | `number` | `10000` |

Updating preferences triggers a recalculation of `preferenceScore` in the matching queue.

---

[◀ Previous (Auth API Reference)](auth.md) | [Next (Resume API Reference) ▶](resume.md)
