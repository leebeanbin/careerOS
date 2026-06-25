# CareerOS 전반적 점검 프로세스

전체 코드베이스의 품질·보안·정합성을 순서대로 점검하는 체크리스트.  
각 항목은 실제 grep/read 명령으로 확인하도록 설계됨.

---

## 0. 환경 전제 확인

```bash
# 컴파일 오류 없는지
./gradlew compileJava -q

# 전체 테스트 통과 여부
./gradlew test
```

실패가 있으면 다음 단계로 넘어가지 않음.

---

## 1. 인증 / 보안 점검

### 1-1. 공개 경로 목록 확인
`SecurityConfig.java`의 `permitAll()` 목록을 읽는다.  
의도하지 않은 경로가 열려있지 않은지 확인:

```bash
grep -n "permitAll\|antMatcher\|requestMatchers" \
  src/main/java/com/careeros/global/config/SecurityConfig.java
```

기대값: `/api/v1/auth/**`, `/actuator/health` 만 공개.

### 1-2. JWT 필터 동작 확인
`JwtAuthenticationFilter`에서 `securityEnabled` 플래그가 `application.yml`에서만 `false` 인지 확인:

```bash
grep -r "securityEnabled\|security.enabled" src/main/resources/
```

`application-test.yml` 또는 `application-local.yml` 에만 `false` 이어야 함.  
`application.yml` 기본값은 `true`.

### 1-3. @PreAuthorize 누락 확인
어드민 용도인데 `@PreAuthorize` 없는 엔드포인트 탐색:

```bash
grep -rn "ADMIN\|admin" src/main/java/com/careeros/domain/ \
  | grep -v "@PreAuthorize\|UserRole\|JobStatus\|test"
```

### 1-4. @EnableMethodSecurity 활성화 여부

```bash
grep -rn "EnableMethodSecurity" src/main/java/
```

`SecurityConfig` 또는 별도 설정 클래스에 반드시 존재해야 함.

### 1-5. IP 제한 경로 확인
`/actuator/**`, `/internal/**` 가 IP 화이트리스트로 막혀있는지:

```bash
grep -n "ipAddress\|remoteAddress\|hasIpAddress" \
  src/main/java/com/careeros/global/config/SecurityConfig.java
```

---

## 2. HTTP 상태 코드 점검

### 원칙
| 상황 | 코드 |
|------|------|
| 리소스 생성 POST (회원가입, 업로드, 연결) | **201** |
| 비동기 작업 트리거 POST (sync, report) | **202** |
| 본문 없는 DELETE / PATCH | **204** |
| 조회 / 본문 있는 응답 | **200** |

### 확인 명령

```bash
# 200이 맞는지 의심스러운 POST 찾기
grep -rn "ResponseEntity.ok\|ApiResponse.success" \
  src/main/java/com/careeros/domain/ \
  | grep "@PostMapping\|PostMapping" | head -20

# DELETE인데 noContent 아닌 곳
grep -B5 "DeleteMapping" src/main/java/com/careeros/domain/**/*Controller.java \
  | grep -v "noContent\|204"
```

### 현재 확인된 상태 코드 (정상)

| 컨트롤러 | 엔드포인트 | 코드 |
|---------|-----------|------|
| AuthController | POST /signup | 201 |
| ResumeController | POST / (upload) | 201 |
| ResumeController | DELETE /{id} | 204 |
| GithubController | POST /connect | 201 |
| GithubController | DELETE /connect | 204 |
| GithubController | POST /sync | 202 |
| JobController | POST /{id}/save | 201 |
| JobController | DELETE /{id}/save | 204 |
| JobController | POST / (admin create) | 201 |
| MatchController | PATCH /{id}/hide | 204 |
| NotificationController | PATCH /{id}/read | 204 |
| NotificationController | PATCH /read-all | 204 |
| NotificationController | DELETE /{id} | 204 |
| UserController | DELETE /me | 204 |
| AdvisorController | POST /report | 202 |

---

## 3. @Transactional 점검

### 원칙
- **읽기 전용 조회**: `@Transactional(readOnly = true)`
- **쓰기(변경·삭제·이벤트 발행)**: `@Transactional`
- 클래스 레벨 `@Transactional`이 없으면 메서드마다 개별 선언 필수

### 확인 명령

```bash
# @Transactional 없는 ServiceImpl 찾기
grep -rL "@Transactional" \
  src/main/java/com/careeros/domain/**/service/*ServiceImpl.java
```

누락 클래스가 있으면 메서드 레벨로 개별 선언 여부 재확인.

---

## 4. @Valid / 입력 검증 점검

### 원칙
- `@RequestBody`에는 반드시 `@Valid` 필요
- String 필드 → `@NotBlank` (null·empty·공백 모두 차단)
- Optional 필드 → 없어도 되는 이유가 명확한지 확인

### 확인 명령

```bash
# @Valid 없는 @RequestBody
grep -rn "@RequestBody" src/main/java/com/careeros/domain/ \
  | grep -v "@Valid\|required = false"
```

`required = false`인 `@RequestBody`는 optional body이므로 `@Valid` 생략이 정상.

---

## 5. 도메인 엔티티 불변식 점검

### 원칙
- 소유권 확인: `assertOwnership(Long userId)` — 본인 것만 수정 가능
- 상태 전이: 유효하지 않은 상태 전이 시 `DomainException` 발행
- 팩토리 메서드: 생성자 대신 `create()` / `of()` 사용

### 확인 명령

```bash
# assertOwnership 구현 현황
grep -rn "assertOwnership" src/main/java/com/careeros/domain/

# 소유자 체크 없이 수정하는 서비스 탐색
grep -rn "\.update\|\.delete\|\.expire\|\.hide" \
  src/main/java/com/careeros/domain/**/service/*ServiceImpl.java \
  | grep -v "assertOwnership\|userId\|test"
```

---

## 6. N+1 / 성능 쿼리 점검

### 원칙
- 루프 안에서 `repository.findById` / `repository.save` → 배치로 교체
- `findByUserId()` 전체 로드 후 Java 필터 → 쿼리 필터로 교체
- MongoDB bulk update: `mongoTemplate.updateMulti()` 사용

### 확인 명령

```bash
# forEach + repository 호출 패턴
grep -rn "forEach.*repository\|repository.*forEach" \
  src/main/java/com/careeros/domain/ | grep -v test
```

---

## 7. 이벤트 리스너 점검

### 원칙
- `@Async` 사용 시 `@Async("eventExecutor")` 로 빈 명시
- `@TransactionalEventListener(phase = AFTER_COMMIT)` 는 트랜잭션 내 이벤트 발행에만 사용  
  (트랜잭션 없는 코드에서 발행 → `@EventListener` 유지)

### 확인 명령

```bash
# @Async 빈 이름 누락
grep -rn "@Async" src/main/java/com/careeros/ \
  | grep -v "eventExecutor\|test"

# TransactionalEventListener 사용 현황
grep -rn "TransactionalEventListener" src/main/java/com/careeros/
```

---

## 8. AI 호출 점검

### 원칙
- 모든 AI 호출은 스키마 검증 + 폴백 존재
- 결과는 `AuditService`로 기록
- 프롬프트 변경 시 `wiki/backend/ai.md` 갱신 필수

### 확인 명령

```bash
# AuditService 호출 누락된 AI 클래스
grep -rn "aiClient\|extractorClient\|AiStructured" \
  src/main/java/com/careeros/domain/ \
  | grep -v "AuditService\|auditService\|test"
```

---

## 9. 스케줄러 / 워커 점검

### 원칙
- `@Scheduled` 메서드에는 반드시 try/catch + 로그
- 워커는 unbounded scan 방어 (null jobId 등 조기 return)
- `fixedDelay` 는 500ms → 최소 1000ms 이상

### 확인 명령

```bash
# try/catch 없는 @Scheduled
grep -B2 -A20 "@Scheduled" \
  src/main/java/com/careeros/domain/**/scheduler/*.java \
  | grep -L "try {"

# fixedDelay 500 확인
grep -rn "fixedDelay.*500\b" src/main/java/com/careeros/
```

---

## 10. README / wiki 정합성 점검

### 원칙
- 새 API 추가 시 `README.md` API Overview 갱신
- AI 동작 변경 시 `wiki/backend/ai.md` 갱신
- 점검 결과로 발견한 패턴은 `wiki/code-review-guide.md` 에 반영

### 확인 명령

```bash
# README에 없는 Controller의 @RequestMapping 목록
grep -rn "@RequestMapping\|@GetMapping\|@PostMapping\|@DeleteMapping\|@PatchMapping" \
  src/main/java/com/careeros/domain/**/controller/*.java \
  | grep -v "test"
```

그 결과를 README API Overview 테이블과 대조.

---

## 점검 완료 기준

| 항목 | 기준 |
|------|------|
| 컴파일 | 오류 0 |
| 테스트 | 전체 통과 |
| 공개 경로 | auth + health 만 |
| 어드민 경로 | 전부 @PreAuthorize("hasRole('ADMIN')") |
| HTTP 코드 | 201/202/204 원칙 준수 |
| @Valid | @RequestBody 전체 (optional 제외) |
| @Transactional | 서비스 메서드 전체 |
| assertOwnership | 소유 변경 메서드 전체 |
| N+1 | 루프 내 개별 쿼리 없음 |
| @Async | 빈 이름 명시 |
| README | 모든 엔드포인트 기재 |
