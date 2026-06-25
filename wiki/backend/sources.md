# Job Sources

## 개요

어떤 외부 소스에서 채용 공고를 수집할 수 있는지 정의한다.  
수집 구현 상세는 [wiki/backend/collector.md](collector.md)를 참조.

상세 소스 계약: `docs/specs/14_Job_Source_API_And_Web_Collection_Spec.md`

---

## JobSourceConfig 엔티티

```
collection: job_source_configs
compound unique index: {source: 1, boardToken: 1}

필드:
  id          — MongoDB ObjectId
  source      — JobSource enum (GREENHOUSE | LEVER | ASHBY | SARAMIN | WANTED | REMOTEOK | MANUAL | UNKNOWN)
  companyName — 회사 이름 (Greenhouse 보드 식별자)
  boardToken  — 소스별 토큰/company slug
  enabled     — @Indexed. true이면 수집 대상
  countryHint — 공고 국가 힌트 (선택)
```

`DataInitializer.seedJobSourceConfigs()` — 앱 시작 시 `job_source_configs`가 비어 있고 환경변수가 설정된 경우 Greenhouse config 자동 시드.

```
환경변수 형식:
  app.collector.greenhouse.board-tokens: "CompanyA:token1,CompanyB:token2"

→ JobSource.GREENHOUSE 엔트리 2개 생성
```

Lever, Ashby, Saramin 등 다른 소스는 운영 스크립트로 직접 삽입.

---

## Admin API (내부 전용)

`/internal/**` — IP 제한 (`/actuator/**`와 동일 화이트리스트). 외부 노출 없음.

| Method | Endpoint | 설명 |
|--------|----------|------|
| POST | `/internal/api/v1/collectors/jobs/run` | 수동 수집 트리거. Body: `{sources?: [JobSource], force?: bool}` |
| GET | `/internal/api/v1/collectors/runs` | 최근 CollectionRun 이력. Query: `limit(max=100, default=20)` |

`POST /run` — `sources=null`이면 전체 소스 수집. `force=true`이면 contentHash 비교 없이 전부 재수집.

---

## MVP Sources

### Greenhouse

- 공식 Job Board API 사용.
- GET 엔드포인트 인증 불필요 (public board).
- 회사별 `boardToken` 필요 → `JobSourceConfig.boardToken`.
- contentHash: SHA-256(title + description).

### Saramin

- 공식 Job Search API (신청 승인 후).
- `access-key` 헤더 인증.
- JSON 응답. 일별 쿼터 있음.
- 한국 국내 채용 소스.

### Lever

- `GET /v0/postings/{companyId}` — Basic Auth (API key).
- `commitment` → `EmploymentType` 변환.

### Ashby

- Basic Auth (`jobsRead` 권한).
- `listedOnly=true` 필수 (내부 비공개 포지션 제외).
- 404 응답 → 해당 config 건너뜀.

### Wanted

- API key 인증.
- 중간 rate limit. `JobSourceConfig.boardToken` = API key.

### RemoteOk

- 공개 JSON API — 인증 불필요.
- 6시간마다 수집 (`0 0 */6 * * *`).

---

## Deferred Sources

| 소스 | 이유 |
|------|------|
| LinkedIn | 파트너 제한. 크롤링 금지. |
| JobKorea | API/ToS 검토 전 보류 |
| JobPlanet | API/ToS 검토 전 보류 |
| Indeed | API/ToS 검토 전 보류 |

---

## 크롤링 규칙

공식 API가 없는 소스는 아래 조건을 모두 충족해야만 크롤링 허용:

1. 공식 API 미제공 확인
2. ToS / robots.txt 검토 완료
3. rate limit 정의
4. 소스별 kill switch (enabled=false) 존재
5. 소스별 wiki 페이지 추가

---

## 운영 주의사항

### 소스 추가 절차

1. `JobSource` enum에 소스 값 추가.
2. 신규 `XxxCollector implements JobCollector` 구현.
3. `JobCollectionScheduler`에 cron 메서드 추가.
4. `job_source_configs` 컬렉션에 초기 엔트리 삽입 (DataInitializer 또는 운영 스크립트).
5. 이 페이지에 소스 항목 추가.

### 소스 비활성화

`job_source_configs.enabled = false` → 다음 cron 실행부터 해당 config 수집 건너뜀.  
재활성화: `enabled = true` 업데이트 후 수집 자동 재개.

### 인증 토큰 관리

| 소스 | 토큰 위치 | 보안 |
|------|----------|------|
| Greenhouse | `JobSourceConfig.boardToken` | 공개 토큰 (board-specific), 낮은 위험 |
| Lever | `JobSourceConfig.boardToken` | API key — DB 암호화 고려 ⚠️ |
| Saramin | `app.collector.saramin.access-key` (환경변수) | 환경변수 관리 ✅ |
| Ashby | `JobSourceConfig.boardToken` | API key — DB 암호화 고려 ⚠️ |

`LoggingAspect` PII 필터: `boardToken` 필드가 로그 마스킹 대상에 포함되는지 확인 필요 ⚠️.
