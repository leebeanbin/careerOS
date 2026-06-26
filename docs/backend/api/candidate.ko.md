# 후보자 API 명세서

🌐 [English](./candidate.md) | **한국어**

기본 URL: `/api/v1/candidates`

---

## 후보자 그래프 (Candidate Graph)

| HTTP 메서드 | 엔드포인트 | 상태코드 | 인증 필요 | 설명 |
|--------|----------|--------|------|-------------|
| GET | `/me/graph` | 200 | USER | 내 후보자 프로필 그래프 조회 (스킬, 경력, 선호도 집계 결과) |
| POST | `/me/graph/rebuild` | 202 | USER | 그래프 수동 재빌드 트리거. 비동기 처리 완료 후 `CandidateGraphUpdatedEvent` 발행 |

### 그래프 응답 구조 (Graph Response)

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

### 그래프 재빌드 자동 트리거 조건

후보자 그래프는 다음의 도메인 이벤트가 발생하면 백그라운드에서 자동 재빌드됩니다:
- 기본 이력서 활성화 시 (`ResumeActivatedEvent`)
- GitHub 계정 연동 동기화 완료 시 (`GithubSyncedEvent`)

---

## 구직 선호도 (Candidate Preference)

| HTTP 메서드 | 엔드포인트 | 상태코드 | 인증 필요 | 설명 |
|--------|----------|--------|------|-------------|
| GET | `/me/preference` | 200 | USER | 취업 선호사항 조건 조회 |
| PUT | `/me/preference` | 200 | USER | 취업 선호사항 변경. Body: `{countries[], remoteTypes[], employmentTypes[], salaryMin?, salaryMax?}` |

### 선호도 파라미터 필드 설명

| 필드명 | 타입 | 예시 |
|-------|------|---------|
| `countries` | `string[]` | `["KR", "US"]` |
| `remoteTypes` | `enum[]` | `["REMOTE", "HYBRID"]` |
| `employmentTypes` | `enum[]` | `["FULL_TIME"]` |
| `salaryMin` | `number` | `5000` (만원 단위, 예: 5,000만원) |
| `salaryMax` | `number` | `10000` |

선호사항 조건이 변경되면 즉시 매칭 큐에 사용자의 `preferenceScore` 재계산 요청이 등록됩니다.

---

[◀ 이전 (인증 API 레퍼런스)](auth.ko.md) | [다음 (이력서 API 레퍼런스) ▶](resume.ko.md)
