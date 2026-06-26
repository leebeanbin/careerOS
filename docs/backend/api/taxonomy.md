# Taxonomy API Reference

🌐 **English** | [한국어](./taxonomy.ko.md)

Base URL: `/api/v1/taxonomy`

---

## Endpoints

| Method | Endpoint | Status | Auth | Description |
|--------|----------|--------|------|-------------|
| GET | `/skills` | 200 | — | Get normalized skill dictionary. Query: `q` (prefix search), `category`, `size` |
| GET | `/role-categories` | 200 | — | List all job role category enums |
| GET | `/countries` | 200 | — | List supported ISO country codes |

### Skill

```json
{
  "id": "skill-python",
  "name": "Python",
  "aliases": ["python3", "py"],
  "category": "LANGUAGE"
}
```

### Skill Categories

| Category | Example |
|----------|------|
| `LANGUAGE` | Python, Java, TypeScript |
| `FRAMEWORK` | Spring Boot, FastAPI, Next.js |
| `DATABASE` | PostgreSQL, MongoDB, Redis |
| `CLOUD` | AWS, GCP, Azure |
| `TOOL` | Docker, Kubernetes, Terraform |
| `ETC` | Others / Miscellaneous |

### RoleCategory

```json
["BACKEND", "FRONTEND", "FULLSTACK", "MOBILE", "DATA", "DEVOPS", "SECURITY", "UNKNOWN"]
```

---

## Purpose

The Taxonomy API provides standardized **normalization keys** for input auto-completion and matching score calculations.
All skill strings extracted from resume PDFs and GitHub repositories are mapped and normalized against this taxonomy catalog.

---

[◀ Previous (Notification API Reference)](notification.md) | [Next (Audit API Reference) ▶](audit.md)
