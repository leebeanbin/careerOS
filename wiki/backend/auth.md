# Auth + User Domain

## 도메인 책임

| 서비스 | 책임 |
|--------|------|
| **AuthService** | 회원가입, 로그인, 토큰 재발급, 로그아웃 |
| **UserService** | 프로필 조회/수정, 회원 탈퇴(소프트 삭제), Admin 사용자 관리 |

---

## API 표면

### Auth (`/api/v1/auth`)

| Method | Endpoint | 응답코드 | 인증 필요 | 설명 |
|--------|----------|---------|-----------|------|
| POST | `/signup` | **201** | ✗ | 회원가입. Body: `{email, password, name}` |
| POST | `/login` | 200 | ✗ | 로그인. 응답: `{accessToken, userId, …}` + `Set-Cookie: refreshToken` (httpOnly) |
| POST | `/reissue` | 200 | Cookie | refreshToken 쿠키로 accessToken + 신규 refreshToken 재발급 |
| POST | `/logout` | 200 | ✓ | 토큰 전체 무효화 + 빈 쿠키 전송 |

### User (`/api/v1/users`)

| Method | Endpoint | 응답코드 | 권한 | 설명 |
|--------|----------|---------|------|------|
| GET | `/me` | 200 | USER | 내 프로필 조회 |
| PATCH | `/me` | 200 | USER | 이름 수정. Body: `{name}` (blank → 400) |
| DELETE | `/me` | **204** | USER | 소프트 삭제 후 토큰 전체 무효화 |
| GET | `/` | 200 | ADMIN | 커서 기반 사용자 목록. Query: `keyword, status, cursor, size` |
| GET | `/{userId}` | 200 | ADMIN | 사용자 단건 조회 |
| PATCH | `/{userId}/role` | 200 | ADMIN | 역할 변경. Body: `{role: USER|ADMIN}` |
| PATCH | `/{userId}/status` | 200 | ADMIN | 상태 변경. Body: `{status: ACTIVE|DEACTIVATED}` |

---

## 핵심 플로우

### 토큰 순환 (Rotation)

```
login
  → accessToken  (JWT, 1h) → Redis[access:{userId}]
  → refreshToken (UUID)    → Redis[refresh:{token}] + Cookie(httpOnly, Secure, SameSite=Strict, 7d)

reissue
  1. 쿠키에서 refreshToken 추출 (null → 401)
  2. Redis findUserIdByRefreshToken → userId (미존재 → 401)
  3. isRefreshTokenValid(userId, token) 검증 (불일치 → 401)
  4. 신규 accessToken + refreshToken 발급
  5. deleteRefreshToken(userId) → saveRefreshToken(userId, new) [non-atomic, 두 명령]
  6. 신규 쿠키 전송

logout
  → deleteAll(userId) [access + refresh 동시 삭제]
  → 만료된 빈 쿠키(maxAge=0) 전송
```

### 회원가입 이벤트 체인

```
signup
  → userRepository.save(user)
  → publishEvent(UserCreatedEvent(userId))
     → (리스너) CandidateGraph 초기화, 기타 downstream
```

### 소프트 삭제 체인

```
deleteMe
  → user.deactivate()      (status = DEACTIVATED)
  → userRepository.save()
  → redisTokenRepository.deleteAll(userId)   ← 즉시 접근 차단
  → publishEvent(UserDeactivatedEvent)
```

---

## 운영 주의사항

### A. 동시성 / 분산 환경

| 시나리오 | 위험도 | 현황 | 대응 |
|----------|--------|------|------|
| 동일 email 동시 가입 | 낮음 | `existsByEmail()` 선행 체크 + DB unique constraint (`@Column(unique=true)`) | DataIntegrityViolationException → GlobalExceptionHandler 400 처리 확인 필요 |
| 동시 reissue (병렬 요청) | 중간 | deleteRefreshToken + saveRefreshToken 두 명령 비원자적 → 두 토큰이 잠깐 공존 가능 | 현재 규모 수용 가능. 트래픽 증가 시 Lua script 원자화 고려 |

### B. DB / 쿼리 성능

| 쿼리 | 인덱스 | 비고 |
|------|--------|------|
| `findByEmail` | `users.email` UNIQUE index ✅ | 빠름 |
| `getByIdOrThrow` | PK ✅ | 빠름 |
| `searchUsers` (keyword/status 필터) | 인덱스 없음 ⚠️ | 사용자 수 증가 시 `(status, id DESC)` 복합 인덱스 추가 필요 |

### C. 외부 의존성 장애 격리

- **Redis 다운**: login/reissue/logout/deleteMe 모두 실패. fallback 없음.
  → 운영: Redis Sentinel 또는 Cluster 구성 필수. 토큰 저장 실패 시 롤백 정책 정의 필요.

### D. 큐 / 비동기 처리

- `UserCreatedEvent` / `UserDeactivatedEvent` 는 트랜잭션 커밋 후 발행 (`@Transactional` 메서드 내 publishEvent).
  → 이벤트 리스너 실패가 사용자 생성 트랜잭션을 롤백하지 않음 (의도된 설계).
  → 리스너가 @Async일 경우 예외가 상위로 전파되지 않으므로 로깅 필수.

### E. 메모리 / 스레드

- `searchUsers` pageable 기반 → unbounded 조회 없음 ✅
- 모든 상태는 DB/Redis에 외부화. Singleton 내 mutable 상태 없음 ✅

### F. 보안 / 데이터 무결성

| 항목 | 상태 |
|------|------|
| 비밀번호 해시 | BCrypt(strength=10) ✅ |
| refreshToken 로그 노출 | 없음 ✅ (UUID 값 로깅 코드 없음) |
| X-User-Id 소유권 검증 | UserService: `getByIdOrThrow(userId)` 경유 — JWT가 만든 userId 사용, 타 사용자 접근 불가 ✅ |
| 탈퇴 후 동일 email 재등록 | **차단됨** — `existsByEmail()`이 status 무관 조회. DEACTIVATED 계정도 email 점유. 재가입 허용 여부는 정책 결정 사항 |
| 관리자 엔드포인트 | `@PreAuthorize("hasRole('ADMIN')")` + JWT role claim 검증 ✅ |

### G. CORS 설정 (`SecurityConfig.corsConfigurationSource`)

```yaml
app.security.cors-origins: ${CORS_ORIGINS:http://localhost:5173}
```

| 설정 | 값 |
|------|----|
| allowedOriginPatterns | `app.security.cors-origins` (단일 값 또는 와일드카드 패턴) |
| allowedMethods | GET, POST, PUT, PATCH, DELETE, OPTIONS |
| allowedHeaders | `*` (모든 헤더 허용) |
| allowCredentials | `true` (refreshToken 쿠키 전달 필요) |

**운영 주의**: `allowedOriginPatterns`에 `*` 와일드카드와 `allowCredentials=true`를 동시에 사용할 수 없음 (Spring Security 제약). 다중 origin 허용 시 콤마 구분 목록 또는 `CorsConfigurationSource`에서 동적 등록 필요.

---

## 테스트 커버리지 매트릭스

| 테스트 클래스 | 유형 | 커버 시나리오 |
|--------------|------|--------------|
| `AuthIntegrationTest` | Integration (Testcontainers) | signup 201, 중복 email 400, login 200+토큰, reissue 200+rotation, getMe 200, patchMe 200, deleteMe 204+DEACTIVATED, logout 후 reissue 401, cookie 없는 reissue 401 |
| `UserControllerTest` | WebMvcTest slice | getMe 200, patchMe 200, patchMe blank→400, deleteMe 204, getUsers[ADMIN] 200, getUsers[USER] 403, updateRole[ADMIN] 200, updateRole[USER] 403, updateStatus[ADMIN] 200, updateStatus[USER] 403 |

### 커버리지 갭 (낮은 우선순위)

| 누락 시나리오 | 이유 |
|--------------|------|
| repository 단위 테스트 | JpaUserRepository는 Spring Data 위임 — 통합 테스트로 충분 |
| 만료된 JWT로 API 호출 | JwtAuthenticationFilter에서 처리 — 별도 security filter 테스트 고려 |
| Admin `getUser /{id}` 단건 | UserControllerTest에 없음 — 낮은 위험 |

---

## 알려진 제약 및 TODO

| # | 제약 | 영향 | 권장 조치 |
|---|------|------|-----------|
| 1 | 탈퇴 후 동일 이메일 재등록 불가 | 사용자 UX | `existsByEmail()` → `existsByEmailAndStatusNot(DEACTIVATED)` 또는 email unique partial index |
| 2 | reissue 비원자적 Redis 명령 | 동시 재발급 시 두 토큰 유효 가능 | Lua script 또는 Redis SET NX 패턴으로 원자화 |
| 3 | Redis HA 없음 | Redis 다운 시 인증 전체 불가 | Redis Sentinel / Cluster 구성 |
| 4 | searchUsers 인덱스 누락 | 사용자 수 증가 시 슬로우 쿼리 | Flyway migration: `CREATE INDEX idx_users_status_id ON users(status, id DESC)` |
| 5 | logout 응답 204 아닌 200 | REST 표준 미준수 (body 없는 logout → 204 권장) | 하위 호환성 고려 후 변경 |
