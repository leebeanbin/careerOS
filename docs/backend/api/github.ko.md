# GitHub 연동 API 명세서

🌐 [English](./github.md) | **한국어**

기본 URL: `/api/v1/github`

---

## 계정 연동 및 프로필 (Connect & Profile)

| HTTP 메서드 | 엔드포인트 | 상태코드 | 인증 필요 | 설명 |
|--------|----------|--------|------|-------------|
| POST | `/connect/oauth` | 200 | USER | GitHub OAuth 인증 코드로 계정 연결. Body: `{code}`. 토큰은 AES-256-GCM 알고리즘으로 안전하게 암호화하여 DB 저장. |
| POST | `/connect/username` | 200 | USER | 공개 GitHub 사용자명으로 연결. Body: `{username}`. 토큰 없이 공개 API 정보만 조회. |
| DELETE | `/disconnect` | 200 | USER | 계정 연동 해제. 저장된 토큰은 즉시 영구 파기하되 기존 레포지토리 분석 정보 이력은 보존. |
| GET | `/profile` | 200 | USER | 연동된 GitHub 프로필 및 동기화 상태 요약 정보 조회 |

### 프로필 응답 예시 (Profile Response)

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

## 동기화 제어 (Sync)

| HTTP 메서드 | 엔드포인트 | 상태코드 | 인증 필요 | 설명 |
|--------|----------|--------|------|-------------|
| POST | `/sync` | 202 | USER | 비동기 저장소 분석 동기화 작업 실행. Body: `{force?: boolean}`. 분산 락(30초 임계치)을 사용하여 중복 호출 차단. |
| GET | `/sync/{syncId}/status` | 200 | USER | 동기화 진행 상태 및 분석 건수 카운트 실시간 확인 |

### 동기화 트리거 응답 예시 (SyncResponse)

```json
{
  "syncId": "sync-uuid",
  "status": "QUEUED"
}
```

### 세부 상태 조회 예시 (SyncStatusResponse)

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

**동기화 상태 라이프사이클:** `QUEUED (대기) → RUNNING (실행 중) → COMPLETED (성공 완료) / FAILED (실패 종료)`

---

## 리포지토리 분석 관리 (Repositories)

| HTTP 메서드 | 엔드포인트 | 상태코드 | 인증 필요 | 설명 |
|--------|----------|--------|------|-------------|
| GET | `/repositories` | 200 | USER | 분석이 완료된 내 저장소 목록 및 추출 스킬 정보 조회 |
| PATCH | `/repositories/{repositoryId}` | 200 | USER | 특정 레포지토리를 스킬 점수 계산에 포함할지 여부 토글. Body: `{included: boolean}` |

### 리포지토리 단건 응답 예시 (RepositoryItem)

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

[◀ 이전 (이력서 API 레퍼런스)](resume.ko.md) | [다음 (채용 공고 API 레퍼런스) ▶](job.ko.md)
