# CareerOS 코드 점검 가이드

## 왜 이 순서인가

CareerOS는 레이어가 명확하게 분리되어 있습니다: 컨트롤러 → 서비스 → 레포지토리 → 도메인 엔티티. 점검도 이 의존 방향 반대로, 즉 **안쪽에서 바깥쪽으로** 가야 합니다. 엔티티가 잘못되면 서비스도 잘못되고, 서비스가 잘못되면 컨트롤러도 잘못됩니다.

---

## Step 1 — 도메인 엔티티 (entity/)

**점검 파일:** `domain/{도메인}/entity/*.java`

**보는 것:**
- 불변 조건(invariant)이 엔티티 내부에서 강제되고 있는가?
  - `assertOwnership(userId)`, `assertActive()` 같은 메서드가 서비스 레이어에서 호출되는가
- 팩토리 메서드(`create()`, `createManual()`)가 유효하지 않은 상태를 만들 수 없는가
- `null` 허용 여부가 `@Column(nullable = false)` 또는 `@NotNull`로 선언되어 있는가

**흔한 문제:**
```java
// 잘못된 예 — 서비스에서 직접 상태를 바꿈
match.setScore(newScore);

// 올바른 예 — 엔티티가 상태 변경 메서드를 갖고 불변 조건을 보호
match.updateScore(newScore); // 내부에서 범위 검증
```

---

## Step 2 — 레포지토리 (repository/)

**점검 파일:** `domain/{도메인}/repository/*.java`, `global/` 하위 Mongo/JPA 어댑터

**보는 것:**

### 2-1. N+1 쿼리 확인
루프 안에서 레포지토리를 호출하면 N+1입니다.
```java
// 위험 — savedIds 개수만큼 쿼리 발생
for (String id : savedIds) {
    jobRepository.findById(id); // N번 호출
}

// 올바른 예 — 1번 쿼리
jobRepository.findByIds(savedIds);
```

### 2-2. 무제한 조회 확인
`findAll()` 또는 필터 없는 `findByStatus(ACTIVE)` 형태가 있으면 데이터가 늘어날수록 OOM 위험입니다.
```java
// 위험
List<Job> jobs = jobRepository.findByStatus(ACTIVE); // 10만 건도 가져옴

// 올바른 예 — limit + cursor
jobRepository.findByStatus(ACTIVE, lastId, limit);
```

### 2-3. `getByIdOrThrow` vs `findById`
존재 보장이 필요한 경우 `findById().orElseThrow()` 대신 `getByIdOrThrow(id)`를 쓰는가?

### 2-4. MongoDB Criteria에서 `ne(true)` 패턴
`boolean` 필드는 기존 문서(구 데이터)에 필드 자체가 없을 수 있습니다. 이때 `.is(false)` 대신 `.ne(true)`를 써야 absent + false 양쪽을 처리합니다.
```java
// 잘못된 예 — hidden 필드가 없는 구 문서를 걸러냄
Criteria.where("hidden").is(false)

// 올바른 예
Criteria.where("hidden").ne(true)
```

---

## Step 3 — 서비스 (service/)

**점검 파일:** `domain/{도메인}/service/*ServiceImpl.java`

**보는 것:**

### 3-1. 인터페이스 의존 여부
`ServiceImpl`이 다른 ServiceImpl을 직접 주입받으면 안 됩니다. 반드시 인터페이스를 통해야 합니다.
```java
// 잘못된 예
@Autowired MatchServiceImpl matchService;

// 올바른 예
@Autowired MatchService matchService;
```

### 3-2. 상태 변경 후 이벤트 발행
도메인 상태가 바뀌면 반드시 이벤트를 발행해야 합니다. 빠진 이벤트는 매치 점수 갱신이나 알림이 누락되는 버그로 이어집니다.
```java
// 체크 포인트: save() 다음 줄에 eventPublisher.publishEvent(...)가 있는가?
jobRepository.save(job);
eventPublisher.publishEvent(new JobNormalizedEvent(...)); // 없으면 버그
```

### 3-3. `@Transactional` 범위
읽기 전용 메서드에는 `@Transactional(readOnly = true)`, 쓰기 메서드에만 `@Transactional`.
클래스 레벨에 `readOnly = true`를 걸고, 쓰기 메서드에 `@Transactional`을 오버라이드하는 패턴이 이 프로젝트의 표준입니다.

### 3-4. 페이지네이션 — offset vs cursor
새로 작성하는 목록 API는 모두 cursor 기반이어야 합니다. `page`/`totalElements` 파라미터가 보이면 마이그레이션 대상입니다.

---

## Step 4 — 컨트롤러 (controller/)

**점검 파일:** `domain/{도메인}/controller/*Controller.java`

**보는 것:**

### 4-1. `@RequestParam(required = false)` — 정상인가?
선택적 필터(keyword, cursor, country, status)에는 `required = false`가 올바릅니다.
```java
// 정상 — 선택적 검색 필터
@RequestParam(required = false) String keyword,

// 의심 — 필수값인데 required = false면 null 체크 누락 가능
@RequestParam(required = false) String matchId  // 이건 @PathVariable이어야 할 가능성
```

기준: 없어도 엔드포인트가 의미 있게 동작하면 `required = false`. 없으면 400 반환이 맞으면 `required = true`(기본값).

### 4-2. `@ModelAttribute` vs 개별 `@RequestParam`
레코드(record) 타입에 `@ModelAttribute`를 쓰면 `defaultValue`가 적용되지 않습니다. cursor/size를 CursorRequest로 받을 때는 반드시 개별 `@RequestParam`으로 받고 수동으로 조합하세요.
```java
// 잘못된 예 — size가 0으로 바인딩될 수 있음
@ModelAttribute CursorRequest cursor

// 올바른 예
@RequestParam(required = false) String cursor,
@RequestParam(defaultValue = "20") int size,
CursorRequest req = CursorRequest.of(cursor, size);
```

### 4-3. ADMIN 엔드포인트에 `@PreAuthorize` 확인
`/admin/**` 또는 관리자 전용 기능 컨트롤러에 `@PreAuthorize("hasRole('ADMIN')")`가 있는가?

### 4-4. 컨트롤러가 서비스 인터페이스에만 의존하는가?
컨트롤러가 `Repository`나 `*Impl`을 직접 주입받으면 안 됩니다.

---

## Step 5 — 보안 (global/security/)

**점검 파일:** `global/security/`, `global/config/SecurityConfig.java`

**보는 것:**

### 5-1. JWT 토큰에 role 클레임 포함 여부
`JwtTokenProvider.generateToken(userId, role)`이 호출될 때 role이 빠지면 ADMIN 사용자가 USER로 인증됩니다.

### 5-2. `/actuator`, `/internal` IP 제한
`SecurityConfig`에서 actuator 엔드포인트가 내부 IP로 제한되어 있는가?

### 5-3. `@EnableMethodSecurity` 활성화 여부
`@PreAuthorize`는 `SecurityConfig`에 `@EnableMethodSecurity`가 없으면 아무 효과가 없습니다.

---

## Step 6 — 워커/스케줄러 (worker/)

**점검 파일:** `domain/*/worker/*.java`

**보는 것:**

### 6-1. 큐에서 꺼낸 jobId가 null일 때 방어
```java
// 잘못된 예 — null이면 findByStatus(ACTIVE) 전체 스캔
String jobId = queue.poll();
List<Job> jobs = (jobId != null) ? ... : jobRepository.findByStatus(ACTIVE); // OOM 폭탄

// 올바른 예
if (jobId == null) { log.warn("..."); return; }
```

### 6-2. `fixedDelay` vs `fixedRate`
AI 호출이 포함된 워커는 `fixedRate` 대신 `fixedDelay`를 써야 합니다. `fixedRate`는 처리 시간과 관계없이 다음 실행을 예약하기 때문에 AI 응답이 느리면 쌓입니다.

권장 값:
- AI 호출 포함 워커 (`AdvisorReportWorker`, `MatchRecalculationWorker`): 2000ms+
- 단순 큐 소비 워커 (`ResumeAnalysisWorker`, `JobNormalizationWorker`): 1000ms

---

## Step 7 — AI 호출 (global/ai/, 각 service/)

**점검 파일:** `global/ai/`, 서비스 내 AI 호출 코드

**보는 것:**

### 7-1. 스키마 검증 + fallback 존재 여부
AI 응답을 파싱한 후 결과가 비어있거나 파싱 실패 시 fallback이 있는가?
```java
try {
    return aiClient.call(...);
} catch (Exception e) {
    log.warn("AI fallback: {}", e.getMessage());
    return ruleBasedFallback.generate(...); // fallback 필수
}
```

### 7-2. `AuditService.recordAiCall()` 호출
AI 호출 후 성공/실패 여부를 `AuditService`에 기록하는가? 기록이 없으면 `/admin/ai-calls` 대시보드에 데이터가 없습니다.

---

## Step 8 — DTO 점검

**점검 파일:** `domain/{도메인}/dto/*.java`

### "DTO가 비어있는 것 같다"는 착각인가, 진짜 문제인가?

| 상황 | 판단 |
|------|------|
| 필드가 1개짜리 request DTO (`UpdateRequest(name)`) | **정상** — PATCH 요청은 바꿀 수 있는 필드만 있으면 됨 |
| 응답 DTO가 필드 없음 (`record EmptyResponse() {}`) | **제거 대상** — `Void` 또는 `ApiResponse<Void>` 사용 |
| 요청 DTO에 필드가 있는데 `@NotBlank`/`@Valid` 없음 | **버그** — 입력 검증 누락 |
| 같은 DTO를 요청/응답에 모두 재사용 | **개선 대상** — 서로 다른 레코드로 분리 |

---

## 점검 체크리스트 요약

```
□ 엔티티: 불변 조건이 내부 메서드로 보호되는가?
□ 레포: 루프 내 단건 조회(N+1)가 없는가?
□ 레포: 무제한 findAll이 없는가?
□ 레포: boolean 쿼리에 ne(true) 패턴이 쓰이는가?
□ 서비스: 상태 변경 후 이벤트를 발행하는가?
□ 서비스: 인터페이스 의존인가? (Impl 직접 주입 금지)
□ 컨트롤러: required = false가 선택적 파라미터에만 쓰이는가?
□ 컨트롤러: @ModelAttribute를 CursorRequest에 쓰지 않는가?
□ 컨트롤러: ADMIN 엔드포인트에 @PreAuthorize가 있는가?
□ 보안: @EnableMethodSecurity가 SecurityConfig에 있는가?
□ 보안: generateToken에 role이 전달되는가?
□ 워커: null jobId 방어가 있는가?
□ 워커: AI 워커가 fixedDelay를 쓰는가?
□ AI: fallback 로직이 있는가?
□ AI: AuditService.recordAiCall이 호출되는가?
□ DTO: 빈 응답은 Void로 처리하는가?
□ DTO: 요청 DTO에 @NotBlank/@Valid 검증이 있는가?
```
