# 적합도 매칭 API 명세서

🌐 [English](./match.md) | **한국어**

기본 URL: `/api/v1/matches`

---

## 사용자 엔드포인트

| HTTP 메서드 | 엔드포인트 | 상태코드 | 인증 필요 | 설명 |
|--------|----------|--------|------|-------------|
| GET | `/` | 200 | USER | 내 추천 채용 공고 매칭 목록 조회. 점수 내림차순 정렬, stale 상태 플래그 포함. Redis 캐시 데이터를 우선 반환. |
| GET | `/{matchId}` | 200 | USER | 매칭 상세 정보 조회 — 가중치 점수 세부 분해(`ScoreBreakdown`) 및 AI 텍스트 설명(`MatchExplanation`) 포함 |
| PATCH | `/{matchId}/hide` | 200 | USER | 매칭 공고 숨기기 (Soft-hide 처리하여 이후 조회 목록에서 제외) |

### 목록 조회 응답 예시 (ListItem Response)

```json
{
  "matchId": "...",
  "jobId": "...",
  "jobTitle": "Backend Engineer",
  "companyName": "Acme Corp",
  "score": 87.4,
  "status": "CALCULATED",
  "stale": false,
  "calculatedAt": "2026-06-25T12:00:00Z"
}
```

### 상세 응답 구조 — 세부 점수 가중치 (ScoreBreakdown)

```json
{
  "skillScore": 42.0,
  "evidenceScore": 18.5,
  "roleScore": 10.0,
  "preferenceScore": 9.0,
  "freshnessScore": 7.9,
  "total": 87.4
}
```

| 점수 차원 | 반영 비중 | 점수 판정 기준 |
|-----------|--------|--------|
| 스킬 점수 (skillScore) | 42% | 후보자의 스킬 맵 vs 공고의 필수/우대 스킬 일치도 |
| 기여 증거 점수 (evidenceScore) | 20% | GitHub 기여 분석 — 실제 커밋 및 언어 사용 통계 가중치 |
| 역할 점수 (roleScore) | 15% | 표준 직군 카테고리(RoleCategory) 일치도 |
| 선호도 점수 (preferenceScore) | 13% | 구직 희망 조건(국가, 근무형태, 고용형태) 충족도 |
| 신선도 점수 (freshnessScore) | 10% | 공고가 올라온 날짜 경과일수에 따른 가중치 보정 |

### AI 맞춤형 텍스트 설명 (MatchExplanation)

```json
{
  "summary": "Python 스킬 강점, Redis 경험 부족",
  "matchedSkills": ["Python", "FastAPI", "PostgreSQL"],
  "missingSkills": ["Redis", "Kubernetes"],
  "preferenceMismatches": ["on-site 전용 공고 (원격 선호)"],
  "generatedBy": "BEANLLM_V2"
}
```

---

## 매칭 상태 라이프사이클 (Match Status Lifecycle)

```
PENDING → CALCULATING → CALCULATED
                     ↘ FAILED
```

- `stale=true`인 상태: 이력서 수정이나 GitHub 재동기화로 후보자 프로필 버전이 변경되어 재연산 큐에서 대기 중인 상태입니다. 이 기간 동안은 이전 버전의 캐싱된 점수가 반환됩니다.

---

[◀ 이전 (채용 공고 API 레퍼런스)](job.ko.md) | [다음 (어드바이저 API 레퍼런스) ▶](advisor.ko.md)
