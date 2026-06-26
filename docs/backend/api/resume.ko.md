# 이력서 API 명세서

🌐 [English](./resume.md) | **한국어**

기본 URL: `/api/v1`

---

## 이력서 관리 (`/api/v1/resumes`)

| HTTP 메서드 | 엔드포인트 | 상태코드 | 인증 필요 | 설명 |
|--------|----------|--------|------|-------------|
| POST | `/resumes` | 201 | USER | PDF 이력서 업로드 (multipart/form-data, 최대 10MB). 응답: `{resumeId, fileName, status=UPLOADED}` |
| GET | `/resumes` | 200 | USER | 내 이력서 목록 조회 (최신 등록 순) |
| GET | `/resumes/{resumeId}` | 200 | USER | 특정 이력서 상세 정보 조회 (파일명, 용량, 상태, 분석완료 여부) |
| GET | `/resumes/{resumeId}/analysis` | 200 | USER | AI 스킬/경력 추출 분석 결과 조회 — `status=ANALYZED` 상태에서만 호출 가능 |
| PATCH | `/resumes/{resumeId}/active` | 200 | USER | 기본 분석 이력서 활성화 설정 (기존 활성 이력서는 비활성화로 자동 전환) |
| DELETE | `/resumes/{resumeId}` | 204 | USER | 이력서 파일 삭제. 활성 상태인 이력서 삭제 요청 시 400 에러 반환 |
| GET | `/resumes/{resumeId}/download` | 200 | USER | 업로드했던 원본 PDF 바이너리 파일 다운로드 (`Content-Type: application/pdf`) |
| GET | `/resumes/{resumeId}/layout-review` | 200 | USER | AI 레이아웃 가독성 및 문서 구조화 피드백 리포트 조회 |

### 이력서 분석 상태 라이프사이클

```
UPLOADED → ANALYZING → ANALYZED
                    ↘ FAILED
```

### 제한 조건
- 사용자당 최대 10개까지 이력서 보관 가능 (초과 시 400 에러 반환)
- 현재 활성화된 기본 이력서는 즉시 삭제 불가 (삭제하려면 먼저 다른 이력서를 활성화해야 함)

---

[◀ 이전 (후보자 API 레퍼런스)](candidate.ko.md) | [다음 (GitHub 연동 API 레퍼런스) ▶](github.ko.md)
