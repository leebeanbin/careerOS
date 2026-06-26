# 채용 공고 API 명세서

🌐 [English](./job.md) | **한국어**

기본 URL: `/api/v1/jobs`

---

## 일반 사용자용 엔드포인트

| HTTP 메서드 | 엔드포인트 | 상태코드 | 인증 필요 | 설명 |
|--------|----------|--------|------|-------------|
| GET | `/` | 200 | 선택 사항 | 채용 공고 조건 검색. 쿼리: `keyword, country, roleCategory, employmentType, remoteType, experienceLevel, source, skill, size, cursor, semantic` |
| GET | `/{jobId}` | 200 | 선택 사항 | 공고 상세 정보 조회 |
| POST | `/{jobId}/apply-click` | 200 | USER | 지원하기 버튼 클릭 로그 기록. 응답: `{jobId, applyUrl}` |
| POST | `/{jobId}/save` | 201 | USER | 공고 북마크(저장) |
| DELETE | `/{jobId}/save` | 204 | USER | 공고 북마크(저장) 취소 |
| GET | `/saved` | 200 | USER | 내가 북마크한 공고 목록 조회 (커서). 쿼리: `cursor, size` |
| GET | `/{jobId}/similar` | 200 | 선택 사항 | 유사한 공고 목록 추천 (벡터 임베딩 연동 검색). 쿼리: `size` |

### 시맨틱 검색 (Semantic Search)

`GET /?keyword=...&semantic=true` — beanllm 임베딩 클라이언트를 통해 텍스트를 벡터로 변환 후 MongoDB `$vectorSearch`로 고속 벡터 유사도 검색을 수행합니다.
임베딩 서비스가 일시적으로 실패할 경우, 기본 텍스트 인덱스를 활용한 전문 검색(Text Search)으로 자동 폴백 처리됩니다.

---

## 관리자용 엔드포인트 (`ADMIN` 권한 필효)

| HTTP 메서드 | 엔드포인트 | 상태코드 | 설명 |
|--------|----------|--------|-------------|
| GET | `/admin` | 200 | 관리용 전체 공고 조회 (커서). 쿼리: `status, source, cursor, size` |
| POST | `/` | 201 | 신규 채용 공고 직접 수동 등록. Body: `{title, companyName, description, applyUrl, roleCategory, country, remoteType, employmentType, experienceLevel}` |
| PATCH | `/{jobId}/status` | 200 | 공고 상태 제어. Body: `{status: ACTIVE\|EXPIRED\|PENDING}` |

---

## 커서 페이지네이션

모든 목록 리턴 엔드포인트는 Base64로 인코딩된 불투명한 커서 규격을 준수합니다:

```json
{
  "items": [...],
  "nextCursor": "eyJpZCI6Ijc4OWFiYyJ9",
  "hasNext": true
}
```

이전 페이지 응답에서 수신한 `nextCursor` 값을 다음 페이지 호출 시 `cursor` 쿼리 파라미터로 넘겨주면 다음 데이터 블록을 반환받을 수 있습니다.

---

[◀ 이전 (GitHub 연동 API 레퍼런스)](github.ko.md) | [다음 (적합도 매칭 API 레퍼런스) ▶](match.ko.md)
