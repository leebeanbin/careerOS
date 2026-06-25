# Resume API Reference

Base URL: `/api/v1`

---

## Resume (`/api/v1/resumes`)

| Method | Endpoint | Status | Auth | Description |
|--------|----------|--------|------|-------------|
| POST | `/resumes` | 201 | USER | PDF 업로드 (multipart/form-data, max 10MB). 응답: `{resumeId, fileName, status=UPLOADED}` |
| GET | `/resumes` | 200 | USER | 내 이력서 목록 (최신순) |
| GET | `/resumes/{resumeId}` | 200 | USER | 이력서 상세 (파일명, 크기, 상태, 분석 여부) |
| GET | `/resumes/{resumeId}/analysis` | 200 | USER | AI 분석 결과 (스킬, 경력, 학력, 요약) — status=ANALYZED일 때만 유효 |
| PATCH | `/resumes/{resumeId}/active` | 200 | USER | 활성 이력서 전환. 기존 활성 → 비활성, 대상 → 활성 |
| DELETE | `/resumes/{resumeId}` | 204 | USER | 삭제. 활성 이력서 삭제 시 400 반환 |
| GET | `/resumes/{resumeId}/download` | 200 | USER | PDF 바이트 다운로드 (`Content-Type: application/pdf`) |
| GET | `/resumes/{resumeId}/layout-review` | 200 | USER | AI 레이아웃 피드백 (가독성, 구조, 개선 제안) |

### Resume Status Flow

```
UPLOADED → ANALYZING → ANALYZED
                    ↘ FAILED
```

### 제약
- 이력서 최대 10개 (초과 시 400)
- 활성 이력서는 삭제 불가 (먼저 다른 이력서를 활성화해야 함)

---

> Full flow documentation: [wiki/backend/resume.md](../../../wiki/backend/resume.md)
