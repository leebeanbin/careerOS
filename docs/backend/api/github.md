# GitHub API Reference

🌐 **English** | [한국어](./github.ko.md)

Base URL: `/api/v1/github`

---

## Connect & Profile

| Method | Endpoint | Status | Auth | Description |
|--------|----------|--------|------|-------------|
| POST | `/connect/oauth` | 200 | USER | Connect using GitHub OAuth authorization code. Body: `{code}`. Token is securely saved using AES-256-GCM encryption. |
| POST | `/connect/username` | 200 | USER | Connect using a public username. Body: `{username}`. Relies only on public APIs, no authentication token saved. |
| DELETE | `/disconnect` | 200 | USER | Disconnect account. Revokes stored OAuth tokens. Keeps existing repository sync metrics database records. |
| GET | `/profile` | 200 | USER | Retrieve connected GitHub profile details |

### Profile Response

```json
{
  "id": "gh-profile-xxx",
  "username": "leebeanbin",
  "connectedByOAuth": true,
  "connectedAt": "2026-06-01T09:00:00Z",
  "lastSyncedAt": "2026-06-25T08:30:00Z"
}
```

---

## Sync

| Method | Endpoint | Status | Auth | Description |
|--------|----------|--------|------|-------------|
| POST | `/sync` | 202 | USER | Start asynchronous repository sync. Body: `{force?: boolean}`. Prevent duplicated concurrent requests via a distributed Redis lock (30s leaseTime). |
| GET | `/sync/{syncId}/status` | 200 | USER | Poll sync status and counts |

### SyncResponse

```json
{
  "syncId": "sync-uuid",
  "status": "QUEUED"
}
```

### SyncStatusResponse

```json
{
  "syncId": "sync-uuid",
  "status": "COMPLETED",
  "analyzedCount": 12,
  "skippedCount": 3,
  "failedCount": 0,
  "excludedCount": 2,
  "startedAt": "2026-06-25T08:00:00Z",
  "completedAt": "2026-06-25T08:01:45Z"
}
```

**Sync Status Lifecycle:** `QUEUED → RUNNING → COMPLETED / FAILED`

---

## Repositories

| Method | Endpoint | Status | Auth | Description |
|--------|----------|--------|------|-------------|
| GET | `/repositories` | 200 | USER | Retrieve list of analyzed repositories and extracted skills |
| PATCH | `/repositories/{repositoryId}` | 200 | USER | Toggle repository inclusion/exclusion for skill evidence. Body: `{included: boolean}` |

### RepositoryItem

```json
{
  "githubRepositoryId": "123456",
  "name": "my-project",
  "fullName": "leebeanbin/my-project",
  "included": true,
  "analysisStatus": "ANALYZED",
  "skills": ["Python", "FastAPI", "PostgreSQL"]
}
```

---

[◀ Previous (Resume API Reference)](resume.md) | [Next (Job API Reference) ▶](job.md)
