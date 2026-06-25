# Candidate API Reference

Base URL: `/api/v1/candidates`

---

## Candidate Graph

| Method | Endpoint | Status | Auth | Description |
|--------|----------|--------|------|-------------|
| GET | `/me/graph` | 200 | USER | 내 후보 그래프 (스킬, 경력, 선호도 집계 결과) |
| POST | `/me/graph/rebuild` | 202 | USER | 그래프 수동 재빌드 트리거. 비동기 처리 후 `CandidateGraphUpdatedEvent` 발행 |

### Graph response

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

### Graph rebuild triggers

그래프는 다음 이벤트 발생 시 자동 재빌드됩니다:
- 이력서 활성화 (`ResumeActivatedEvent`)
- GitHub 동기화 완료 (`GithubSyncedEvent`)

---

## Candidate Preference

| Method | Endpoint | Status | Auth | Description |
|--------|----------|--------|------|-------------|
| GET | `/me/preference` | 200 | USER | 구직 선호 조회 |
| PUT | `/me/preference` | 200 | USER | 선호 업데이트. Body: `{countries[], remoteTypes[], employmentTypes[], salaryMin?, salaryMax?}` |

### Preference fields

| Field | Type | Example |
|-------|------|---------|
| `countries` | `string[]` | `["KR", "US"]` |
| `remoteTypes` | `enum[]` | `["REMOTE", "HYBRID"]` |
| `employmentTypes` | `enum[]` | `["FULL_TIME"]` |
| `salaryMin` | `number` | `5000` (만원 단위) |
| `salaryMax` | `number` | `10000` |

선호 변경 시 매칭 점수의 `preferenceScore`가 재계산 큐에 등록됩니다.

---

> Full flow: [wiki/backend/candidate.md](../../../wiki/backend/candidate.md)
