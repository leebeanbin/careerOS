# Match API Reference

Base URL: `/api/v1/matches`

---

## User endpoints

| Method | Endpoint | Status | Auth | Description |
|--------|----------|--------|------|-------------|
| GET | `/` | 200 | USER | 내 매칭 목록. 점수 내림차순, stale 여부 포함. Redis 캐시 우선. |
| GET | `/{matchId}` | 200 | USER | 매칭 상세 — `ScoreBreakdown` + `MatchExplanation` 포함 |
| PATCH | `/{matchId}/hide` | 200 | USER | 매칭 숨기기 (soft-hide, 목록에서 제외) |

### ListItem response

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

### DetailResponse — ScoreBreakdown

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

| Dimension | Weight | Source |
|-----------|--------|--------|
| skillScore | 42% | 후보 스킬 vs. 공고 required/preferred 스킬 |
| evidenceScore | 20% | GitHub repo 분석 — commit 활동, 언어 분포 |
| roleScore | 15% | 직군 분류(RoleCategory) 일치 |
| preferenceScore | 13% | 후보 선호(국가, 원격, 고용형태) 충족 |
| freshnessScore | 10% | 공고 게시 일자 (신선도 보정) |

### MatchExplanation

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

## Match status lifecycle

```
PENDING → CALCULATING → CALCULATED
                     ↘ FAILED
```

`stale=true`: 후보 그래프 업데이트 후 재계산 대기 중. 점수는 이전 값 표시.

---

> Score algorithm: [docs/backend/architecture/match-score-breakdown.png](../architecture/match-score-breakdown.png)  
> Full flow: [wiki/backend/matching.md](../../../wiki/backend/matching.md)
