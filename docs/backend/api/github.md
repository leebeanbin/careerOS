# GitHub API Reference

Base URL: `/api/v1/github`

---

## Connect & Profile

| Method | Endpoint | Status | Auth | Description |
|--------|----------|--------|------|-------------|
| POST | `/connect/oauth` | 200 | USER | OAuth code로 연결. Body: `{code}`. GitHub 토큰 AES-256-GCM 암호화 저장. |
| POST | `/connect/username` | 200 | USER | Public username으로 연결. Body: `{username}`. 토큰 없이 공개 API만 사용. |
| DELETE | `/disconnect` | 200 | USER | 연결 해제. 토큰 파기, 레포 분석 데이터 유지. |
| GET | `/profile` | 200 | USER | 연결된 GitHub 프로필 정보 |

### Profile response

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
| POST | `/sync` | 202 | USER | 동기화 시작. Body: `{force?: boolean}`. 분산락(30s leaseTime)으로 중복 방지. |
| GET | `/sync/{syncId}/status` | 200 | USER | 동기화 진행 상태 조회 |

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

**Sync status lifecycle:** `QUEUED → RUNNING → COMPLETED / FAILED`

---

## Repositories

| Method | Endpoint | Status | Auth | Description |
|--------|----------|--------|------|-------------|
| GET | `/repositories` | 200 | USER | 분석된 레포지토리 목록 (스킬 추출 결과 포함) |
| PATCH | `/repositories/{repositoryId}` | 200 | USER | 레포지토리 포함/제외 토글. Body: `{included: boolean}` |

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

> Security note: OAuth 토큰은 AES-256-GCM으로 암호화. [security-config.md](../security/security-config.md)  
> Full flow: [wiki/backend/github.md](../../../wiki/backend/github.md)
