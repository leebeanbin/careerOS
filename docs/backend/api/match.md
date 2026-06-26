# Match API Reference

🌐 **English** | [한국어](./match.ko.md)

Base URL: `/api/v1/matches`

---

## User Endpoints

| Method | Endpoint | Status | Auth | Description |
|--------|----------|--------|------|-------------|
| GET | `/` | 200 | USER | Get my matching listings. Sorted by score descending. Returns stale flag. Pulls from Redis cache first. |
| GET | `/{matchId}` | 200 | USER | Get match details — includes `ScoreBreakdown` + `MatchExplanation` |
| PATCH | `/{matchId}/hide` | 200 | USER | Hide match (soft-hide, excludes from subsequent query results) |

### ListItem Response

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
| skillScore | 42% | Candidate skills vs. Job required/preferred skills |
| evidenceScore | 20% | GitHub repo heuristic analysis — commit logs, languages used |
| roleScore | 15% | RoleCategory matching |
| preferenceScore | 13% | Job preferences matching (country, remote type, employment type) |
| freshnessScore | 10% | Job post date freshness offset |

### MatchExplanation

```json
{
  "summary": "Strong Python skills, but lacks Redis experience",
  "matchedSkills": ["Python", "FastAPI", "PostgreSQL"],
  "missingSkills": ["Redis", "Kubernetes"],
  "preferenceMismatches": ["On-site job listing (User prefers REMOTE)"],
  "generatedBy": "BEANLLM_V2"
}
```

---

## Match Status Lifecycle

```
PENDING → CALCULATING → CALCULATED
                     ↘ FAILED
```

`stale=true`: Re-calculation pending after the candidate profile graph is updated. Score will display the cached outdated value until calculation completes.

---

[◀ Previous (Job API Reference)](job.md) | [Next (AI Advisor API Reference) ▶](advisor.md)
