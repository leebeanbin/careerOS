# Auth + User Domain Analysis

## 인벤토리

| 레이어 | 파일 | 역할 |
|--------|------|------|
| Controller | AuthController.java | 회원가입/로그인/토큰재발급/로그아웃 |
| Controller | UserController.java | 프로필 CRUD + Admin 사용자 관리 |
| Service | AuthServiceImpl.java | 인증 플로우, 토큰 발급/무효화 |
| Service | UserServiceImpl.java | 사용자 상태 변경, Admin 기능 |
| Entity | User.java | users 테이블, email unique constraint 존재 |
| DTO | AuthDto.java | SignupRequest/Response, LoginRequest/Response, TokenResponse |
| DTO | UserDto.java | ProfileResponse, UpdateRequest/Response, AdminUserResponse |
| Event | UserCreatedEvent, UserUpdatedEvent, UserDeactivatedEvent | 상태 변화 이벤트 발행 |
| Repository | JpaUserRepository (Port-Adapter 패턴) | PostgreSQL |

## 테스트 커버리지 매트릭스

| 시나리오 | 존재 | 파일 | 비고 |
|----------|------|------|------|
| signup 201 | ❌ | AuthIntegrationTest | 테스트가 200 기대 (실제 201) — 픽스 대상 |
| signup 중복 이메일 400 | ✅ | AuthIntegrationTest | 시나리오 맞으나 signup 단계 assertion 틀림 |
| login 200 + 토큰 발급 | ✅ | AuthIntegrationTest | 정상 |
| reissue 200 + 토큰 교체 | ✅ | AuthIntegrationTest | 정상 |
| login 잘못된 비밀번호 401 | ✅ | AuthIntegrationTest | 정상 |
| getMe 200 | ✅ | AuthIntegrationTest + UserControllerTest | 정상 |
| patchMe 200 | ✅ (통합) / ❌ (슬라이스) | AuthIntegrationTest | UserControllerTest에 없음 — 추가 대상 |
| patchMe 빈 이름 400 | ❌ | 없음 | validation 미커버 — 추가 대상 |
| deleteMe 204 | ❌ | AuthIntegrationTest | 200 기대 (실제 204) — 픽스 대상 |
| deleteMe 후 상태 DEACTIVATED | ✅ | AuthIntegrationTest | deleteMe 204 assertion 픽스 후 통과 |
| logout 후 reissue 401 | ❌ | 없음 | 토큰 무효화 검증 없음 — 추가 대상 |
| cookie 없이 reissue 401 | ❌ | 없음 | 누락 — 추가 대상 |
| Admin getUsers 200 | ✅ | UserControllerTest | 정상 |
| Admin getUsers 비관리자 403 | ✅ | UserControllerTest | 정상 |
| Admin updateRole 200 | ✅ | UserControllerTest | 정상 |
| Admin updateStatus 200 | ✅ | UserControllerTest | 정상 |

## 공통 항목 체크 결과

### A. 동시성 / 분산 환경
- **동일 email 동시 가입**: `existsByEmail()` 체크 후 `save()` — CHECK-THEN-ACT 패턴으로 Race Condition 존재.
  그러나 `users.email`에 `@Column(unique=true)` (DB constraint) 있음 → 두 번째 save가 DataIntegrityViolationException 발생.
  GlobalExceptionHandler에서 적절히 처리되면 결과적으로 안전하나, 현재 처리 코드 확인 필요.
- **refreshToken Redis 동시 재발급**: reissue 시 구 토큰 삭제 + 신 토큰 저장이 atomic하지 않음 (두 Redis 명령).
  동시 reissue 요청 시 두 새 토큰이 모두 유효해질 가능성 있음. 현재 서비스 규모에서는 수용 가능한 수준.

### B. DB / 쿼리 성능
- `findByEmail()` — email 컬럼에 unique index 존재하므로 빠름 ✅
- `getByIdOrThrow()` — PK 조회, 문제없음 ✅
- `searchUsers()` — cursor 기반 페이지네이션, keyword/status 필터 → 해당 컬럼 인덱스 필요 여부 검토 필요

### C. 외부 의존성 장애 격리
- Redis(토큰 저장) 다운 시: login/reissue/logout 모두 실패. 현재 fallback 없음.
  운영 주의: Redis failover 구성 필요.

### D. 큐 / 비동기 처리
- `UserCreatedEvent` 발행 후 이벤트 리스너 처리(@Async) — 이벤트 실패 시 사용자 생성 롤백 없음 (이벤트는 커밋 후 발행 패턴 이므로 정상 설계).

### E. 메모리 / 스레드
- 해당 없음 (unbounded 조회 없음, Singleton 상태 없음)

### F. 보안 / 데이터 무결성
- **Soft delete 후 동일 email 재등록 불가**: `existsByEmail()`이 상태 무관 조회하므로, DEACTIVATED 사용자와 동일 이메일 재등록 불가.
  실무 정책 결정 필요: "탈퇴 후 같은 이메일 재가입 허용 여부"
- **패스워드 해시**: BCrypt(10) 사용 ✅
- **refreshToken 로그 노출**: AuthServiceImpl 내 토큰 값 직접 로깅 없음 ✅
- **X-User-Id 헤더**: JwtAuthenticationFilter가 JWT 검증 후 주입. `app.security.enabled=false` 시 헤더 직접 읽음 (개발용).

## 발견된 문제 및 커밋 계획

| # | 커밋 메시지 | 변경 파일 |
|---|-------------|-----------|
| 1 | fix(test): align auth signup 201 and deleteMe 204 assertions | AuthIntegrationTest.java (7곳) |
| 2 | test(user): add patchMe and deleteMe slice tests to UserControllerTest | UserControllerTest.java |
| 3 | test(auth): add logout-invalidation and missing-cookie edge case tests | AuthIntegrationTest.java |
