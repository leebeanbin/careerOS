# Resume API Reference

🌐 **English** | [한국어](./resume.ko.md)

Base URL: `/api/v1`

---

## Resume (`/api/v1/resumes`)

| Method | Endpoint | Status | Auth | Description |
|--------|----------|--------|------|-------------|
| POST | `/resumes` | 201 | USER | Upload PDF (multipart/form-data, max 10MB). Response: `{resumeId, fileName, status=UPLOADED}` |
| GET | `/resumes` | 200 | USER | List user's resumes (ordered by most recent) |
| GET | `/resumes/{resumeId}` | 200 | USER | Get details of a specific resume (file name, size, status, parsed flag) |
| GET | `/resumes/{resumeId}/analysis` | 200 | USER | Get AI analysis results (extracted skills, experience, education, summary) — valid only when status=ANALYZED |
| PATCH | `/resumes/{resumeId}/active` | 200 | USER | Set primary active resume. Deactivates current active resume, activates target |
| DELETE | `/resumes/{resumeId}` | 204 | USER | Delete specific resume. Returns 400 Bad Request if the target is active |
| GET | `/resumes/{resumeId}/download` | 200 | USER | Download raw PDF bytes (`Content-Type: application/pdf`) |
| GET | `/resumes/{resumeId}/layout-review` | 200 | USER | Get AI-driven layout review feedback (readability, structure, formatting improvements) |

### Resume Status Flow

```
UPLOADED → ANALYZING → ANALYZED
                    ↘ FAILED
```

### Constraints
- Maximum 10 resumes per user (attempts to exceed will return 400 Bad Request)
- Currently active resume cannot be deleted directly (must set another resume as active first)

---

[◀ Previous (Candidate API Reference)](candidate.md) | [Next (GitHub API Reference) ▶](github.md)
