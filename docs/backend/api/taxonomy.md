# Taxonomy API Reference

Base URL: `/api/v1/taxonomy`

---

## Endpoints

| Method | Endpoint | Status | Auth | Description |
|--------|----------|--------|------|-------------|
| GET | `/skills` | 200 | — | 정규화된 스킬 목록. Query: `q` (접두사 검색), `category`, `size` |
| GET | `/role-categories` | 200 | — | 직군 분류 enum 목록 |
| GET | `/countries` | 200 | — | 지원 국가 코드 목록 |

### Skill

```json
{
  "id": "skill-python",
  "name": "Python",
  "aliases": ["python3", "py"],
  "category": "LANGUAGE"
}
```

### Skill categories

| category | 예시 |
|----------|------|
| `LANGUAGE` | Python, Java, TypeScript |
| `FRAMEWORK` | Spring Boot, FastAPI, Next.js |
| `DATABASE` | PostgreSQL, MongoDB, Redis |
| `CLOUD` | AWS, GCP, Azure |
| `TOOL` | Docker, Kubernetes, Terraform |
| `ETC` | 기타 |

### RoleCategory

```json
["BACKEND", "FRONTEND", "FULLSTACK", "MOBILE", "DATA", "DEVOPS", "SECURITY", "UNKNOWN"]
```

---

## 목적

Taxonomy API는 자동완성 UI와 매칭 점수 계산의 **정규화 키**를 제공합니다.  
이력서/GitHub 분석 결과의 스킬명은 이 taxonomy 기준으로 정규화됩니다.

---

> Full flow: [wiki/backend/taxonomy.md](../../../wiki/backend/taxonomy.md)
