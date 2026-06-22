# CareerOS Security, JWT, AOP, and Enum Specification v1.0

This document is the authoritative reference for security architecture, JWT token strategy, global exception handling, AOP configuration, and enum serialization.

All patterns are derived from and extend the `openFinance` implementation.

---

## 1. ApiResponse Structure

CareerOS uses a consistent response wrapper across all endpoints.

### Success

```java
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class ApiResponse<T> {
    private String status;   // "SUCCESS"
    private String code;     // "S000"
    private String message;  // Korean user-facing message
    private T data;
    private String traceId;

    public static <T> ApiResponse<T> success(T data, String message, String traceId) {
        return new ApiResponse<>("SUCCESS", "S000", message, data, traceId);
    }

    public static <T> ApiResponse<T> error(String code, String message, String traceId) {
        return new ApiResponse<>("ERROR", code, message, null, traceId);
    }
}
```

`traceId` is added compared to openFinance. It is injected by `GlobalExceptionHandler` and success response helpers from `MDC.get("traceId")`.

JSON output (success):

```json
{
  "status": "SUCCESS",
  "code": "S000",
  "message": "이력서 업로드가 완료되었습니다.",
  "data": { "resumeId": "resume_001" },
  "traceId": "trace_abc123"
}
```

JSON output (error):

```json
{
  "status": "ERROR",
  "code": "RESUME_NOT_FOUND",
  "message": "이력서를 찾을 수 없습니다.",
  "data": null,
  "traceId": "trace_abc123"
}
```

> NOTE: spec 03 and spec 10 earlier showed `{data, traceId}` without status/code/message wrapper. That was a simplified draft. The canonical structure is this `ApiResponse<T>` format, which mirrors openFinance and adds `traceId`. Use this, not the simplified version.

---

## 2. JWT Token Strategy

CareerOS uses the **Redis whitelist** strategy, same as `openFinance`, with added refresh token support.

### Access Token

- Algorithm: HS256
- Lifetime: 1 hour (shorter than openFinance's 24h because we add refresh tokens)
- Claims: `sub` = userId (Long as String), `iat`, `exp`
- No roles embedded in token — role decisions are made at service layer
- Delivered via response body (`accessToken` field)

### Refresh Token

- Opaque random UUID (not JWT)
- Lifetime: 7 days
- Stored in Redis as: `auth:refresh:{userId}` with TTL 7d
- Delivered via `HttpOnly; Secure; SameSite=Strict` cookie
- Rotation: every `/api/v1/auth/reissue` call issues a new refresh token and invalidates the old one

### Redis Whitelist for Access Token

openFinance stores the current access token in Redis as whitelist:

```text
key:   auth:access:{userId}           ← canonical key (spec 11 Redis schema)
value: {accessToken}
TTL:   same as access token lifetime (1 hour)
```

On every request, `JwtAuthenticationFilter` checks:
1. JWT signature is valid (`tokenProvider.validateToken(token)`)
2. Token matches the Redis-stored token (`redisTokenRepository.isValid(userId, token)`)

This means:
- Re-login immediately invalidates the previous session (only one active access token per user)
- Logout deletes the Redis key and the token becomes invalid before JWT expiry
- Access token leakage window is bounded by Redis key existence, not JWT expiry

### Token Flow

```text
POST /api/v1/auth/login
  -> validate credentials
  -> generate accessToken (JWT, 1h)
  -> generate refreshToken (UUID, 7d)
  -> store accessToken in Redis (auth:access:{userId}, TTL 1h)
  -> store refreshToken in Redis (auth:refresh:{userId}, TTL 7d)
  -> return accessToken in body
  -> set refreshToken in HttpOnly cookie

POST /api/v1/auth/reissue
  -> read refreshToken from HttpOnly cookie
  -> validate refreshToken in Redis
  -> generate new accessToken
  -> generate new refreshToken (rotation)
  -> update Redis entries
  -> return new accessToken in body
  -> set new refreshToken in cookie

POST /api/v1/auth/logout
  -> delete auth:access:{userId} from Redis
  -> delete auth:refresh:{userId} from Redis
  -> clear cookie
```

### RedisTokenRepository

Follows openFinance `RedisTokenRepository` pattern:

```java
// Access token whitelist
private static final String ACCESS_TOKEN_KEY = "auth:access:%d";   // matches spec 11 Redis key schema
private static final long ACCESS_TOKEN_TTL_HOURS = 1L;

// Refresh token
private static final String REFRESH_TOKEN_KEY = "auth:refresh:%d";
private static final long REFRESH_TOKEN_TTL_DAYS = 7L;

void saveAccessToken(Long userId, String token);
boolean isAccessTokenValid(Long userId, String token);
void deleteAccessToken(Long userId);

void saveRefreshToken(Long userId, String refreshToken);
boolean isRefreshTokenValid(Long userId, String refreshToken);
void deleteRefreshToken(Long userId);
void deleteAll(Long userId);  // logout: clears both tokens
```

### JwtTokenProvider

Follows openFinance `JwtTokenProvider` exactly:

```java
@Component
public class JwtTokenProvider implements TokenProvider {
    private final Key key;
    private final long accessTokenValidityMs = 60 * 60 * 1000L; // 1 hour

    public JwtTokenProvider(@Value("${jwt.secret}") String secret) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes());
    }

    public String generateToken(Long userId) { ... }   // subject = String.valueOf(userId)
    public Long parseUserId(String token) { ... }      // Long.parseLong(claims.getSubject())
    public boolean validateToken(String token) { ... } // try/catch all JwtException types
}
```

`jwt.secret` must be at least 256 bits (32 bytes). Enforce at startup, not runtime.

### JwtAuthenticationFilter

Follows openFinance pattern with additions:

```java
public class JwtAuthenticationFilter implements Filter {
    // 1. Allow CORS preflight (OPTIONS)
    // 2. Skip public paths: /api/v1/auth/**, /actuator/health
    // 3. Extract Bearer token from Authorization header
    // 4. validateToken() — if fail, return 401
    // 5. isAccessTokenValid() in Redis — if fail, return 401
    // 6. parseUserId() — set UserContext and SecurityContextHolder
    // 7. MDC.put("traceId", ...) and MDC.put("userId", ...)
    // 8. chain.doFilter()
    // 9. finally: UserContext.clear(), MDC.clear(), SecurityContextHolder.clearContext()
    
    // Development mode: accepts X-User-Id header (app.security.enabled=false)
}
```

MDC setup happens here, not in a separate filter.

### SecurityConfig

```java
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http, JwtAuthenticationFilter jwtFilter) {
        http
            .csrf(csrf -> csrf.disable())
            .cors(cors -> {})
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/api/v1/auth/**").permitAll()
                .requestMatchers("/actuator/health").permitAll()
                .requestMatchers("/internal/**").hasIpAddress("127.0.0.1")  // internal endpoints
                .anyRequest().authenticated()
            )
            .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        // Strength 10 (default). Do not lower below 10.
        // BCrypt at strength 10 takes ~100ms per hash on modern hardware — acceptable for auth endpoints.
        return new BCryptPasswordEncoder(10);
    }
}
```

### UserContext

Follows openFinance exactly:

```java
public class UserContext {
    private static final ThreadLocal<Long> currentUserId = new ThreadLocal<>();

    public static void setUserId(Long userId) { currentUserId.set(userId); }
    public static Long getUserId() { return currentUserId.get(); }
    public static void clear() { currentUserId.remove(); }
}
```

Services and controllers call `UserContext.getUserId()` — never inject `HttpServletRequest`.

### @CurrentUser Annotation

Controllers extract the authenticated userId via a `@CurrentUser` annotation backed by a `HandlerMethodArgumentResolver`. This avoids calling `UserContext.getUserId()` directly inside controller methods and keeps the extraction point explicit.

```java
// global/security/CurrentUser.java
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
public @interface CurrentUser {}

// global/security/CurrentUserArgumentResolver.java
@Component
public class CurrentUserArgumentResolver implements HandlerMethodArgumentResolver {

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.hasParameterAnnotation(CurrentUser.class)
            && parameter.getParameterType().equals(Long.class);
    }

    @Override
    public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
                                   NativeWebRequest webRequest, WebDataBinderFactory binderFactory) {
        Long userId = UserContext.getUserId();
        if (userId == null) {
            throw new DomainException(ErrorCode.UNAUTHORIZED, "인증 정보가 없습니다.");
        }
        return userId;
    }
}
```

Register the resolver in `WebConfig`:

```java
@Configuration
public class WebConfig implements WebMvcConfigurer {
    private final CurrentUserArgumentResolver currentUserArgumentResolver;

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(currentUserArgumentResolver);
    }
}
```

Usage in controllers:

```java
@GetMapping("/api/v1/resumes")
public ResponseEntity<ApiResponse<ResumeDto.ListResponse>> listResumes(
        @CurrentUser Long userId) {
    return ResponseEntity.ok(ApiResponse.success(resumeService.list(userId), "이력서 목록 조회가 완료되었습니다.", traceId()));
}
```

Rules:
- `@CurrentUser` is only valid on `Long` parameters of authenticated endpoints.
- Never use `@CurrentUser` on public endpoints — the resolver throws `UNAUTHORIZED` if `UserContext` is empty.
- In local/test mode (`app.security.enabled=false`), `JwtAuthenticationFilter` populates `UserContext` from the `X-User-Id` header, so `@CurrentUser` still works without a real JWT.

---

## 3. GlobalExceptionHandler

`@RestControllerAdvice` handles all exception types. Follows openFinance and adds CareerOS-specific cases.

```java
@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    // 1. Business domain errors (4xx) — WARN
    @ExceptionHandler(DomainException.class)
    public ResponseEntity<ApiResponse<Void>> handleDomainException(DomainException e) {
        log.warn("[{}] {} - traceId={}", e.getErrorCode().getCode(), e.getMessage(), traceId());
        return ResponseEntity
            .status(e.getErrorCode().getHttpStatus())
            .body(ApiResponse.error(e.getErrorCode().getCode(), e.getMessage(), traceId()));
    }

    // 2. Bean Validation failures (@Valid) — WARN
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Void>> handleValidation(MethodArgumentNotValidException e) {
        String detail = e.getBindingResult().getFieldErrors().stream()
            .map(err -> err.getField() + ": " + err.getDefaultMessage())
            .collect(Collectors.joining(", "));
        log.warn("Validation failed: {} - traceId={}", detail, traceId());
        return ResponseEntity.badRequest()
            .body(ApiResponse.error(ErrorCode.INVALID_REQUEST.getCode(),
                "입력값이 올바르지 않습니다. (" + detail + ")", traceId()));
    }

    // 3. Invalid JSON body — WARN
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiResponse<Void>> handleNotReadable(HttpMessageNotReadableException e) {
        log.warn("Unreadable HTTP message - traceId={}", traceId());
        return ResponseEntity.badRequest()
            .body(ApiResponse.error(ErrorCode.INVALID_REQUEST.getCode(),
                "요청 본문을 읽을 수 없습니다. JSON 형식을 확인하세요.", traceId()));
    }

    // 4. Path variable type mismatch (/jobs/abc when Long expected) — WARN
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiResponse<Void>> handleTypeMismatch(MethodArgumentTypeMismatchException e) {
        log.warn("Type mismatch: param={} value={} - traceId={}", e.getName(), e.getValue(), traceId());
        return ResponseEntity.badRequest()
            .body(ApiResponse.error(ErrorCode.INVALID_REQUEST.getCode(),
                "경로 변수 타입이 올바르지 않습니다: " + e.getName(), traceId()));
    }

    // 5. Spring Security authorization failure — WARN (not ERROR)
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiResponse<Void>> handleAccessDenied(AccessDeniedException e) {
        log.warn("Access denied - traceId={}", traceId());
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
            .body(ApiResponse.error(ErrorCode.FORBIDDEN.getCode(), "접근 권한이 없습니다.", traceId()));
    }

    // 6. 404 for wrong paths — no log (noisy)
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiResponse<Void>> handleNoResource(NoResourceFoundException e) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
            .body(ApiResponse.error(ErrorCode.RESOURCE_NOT_FOUND.getCode(), "존재하지 않는 경로입니다.", traceId()));
    }

    // 7. Catch-all unknown exceptions — ERROR with full stack trace
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleGeneral(Exception e) {
        log.error("Unhandled exception - traceId={}", traceId(), e);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
            .body(ApiResponse.error(ErrorCode.INTERNAL_SERVER_ERROR.getCode(),
                "서버 내부 오류가 발생했습니다.", traceId()));
    }

    private String traceId() {
        String id = MDC.get("traceId");
        return id != null ? id : "unknown";
    }
}
```

Rules:
- `DomainException` — WARN, no stack trace.
- Validation exceptions — WARN, field detail in message.
- `AccessDeniedException` — WARN, no stack trace.
- `NoResourceFoundException` — no log (path 404 is too noisy).
- All other `Exception` — ERROR with full stack trace.
- Never expose internal class names or stack traces in the response body.
- Always include `traceId` in every error response.

---

## 4. AOP Configuration

### LoggingAspect

Follows openFinance `LoggingAspect` with PII protection:

```java
@Aspect
@Component
@Slf4j
public class LoggingAspect {

    @Around("execution(public * com.careeros.domain.*.service..*ServiceImpl.*(..))")
    public Object logExecution(ProceedingJoinPoint joinPoint) throws Throwable {
        String className = joinPoint.getTarget().getClass().getSimpleName();
        String methodName = joinPoint.getSignature().getName();
        int argCount = joinPoint.getArgs().length;

        // Do NOT log arg values — they may contain resume text, tokens, file content
        log.debug("[ENTER] {}.{}() - args:{} - traceId={}", className, methodName, argCount, traceId());

        long start = System.currentTimeMillis();
        try {
            Object result = joinPoint.proceed();
            long ms = System.currentTimeMillis() - start;
            log.debug("[EXIT] {}.{}() - {}ms - traceId={}", className, methodName, ms, traceId());
            return result;
        } catch (Throwable t) {
            long ms = System.currentTimeMillis() - start;
            log.error("[ERROR] {}.{}() - {}ms - {} - traceId={}",
                className, methodName, ms, t.getClass().getSimpleName(), traceId(), t);
            throw t;
        }
    }

    private String traceId() {
        String id = MDC.get("traceId");
        return id != null ? id : "unknown";
    }
}
```

**Difference from openFinance**: openFinance logs `Arrays.toString(args)` which can expose PII (resume text, tokens). CareerOS must log only arg count.

Pointcut targets only `*ServiceImpl` — not repositories, event listeners, or infrastructure classes.

### DistributedLockAspect

Follows openFinance `DistributedLockAspect` exactly:

```java
@Aspect
@Component
@RequiredArgsConstructor
@Slf4j
public class DistributedLockAspect {

    private final LockManager lockManager;

    @Around("@annotation(distributedLock)")
    public Object lock(ProceedingJoinPoint joinPoint, DistributedLock distributedLock) throws Throwable {
        String lockKey = parseSpelKey(
            ((MethodSignature) joinPoint.getSignature()).getParameterNames(),
            joinPoint.getArgs(),
            distributedLock.key()
        );
        String lockValue = UUID.randomUUID().toString();

        boolean acquired = lockManager.acquire(lockKey, lockValue,
            distributedLock.waitTime(), distributedLock.leaseTime());

        if (!acquired) {
            log.warn("Lock acquisition failed - key={} - traceId={}", lockKey, traceId());
            throw new DomainException(ErrorCode.INTERNAL_SERVER_ERROR, "동시 요청으로 인해 처리에 실패했습니다.");
        }

        try {
            return joinPoint.proceed();
        } finally {
            lockManager.release(lockKey, lockValue);
        }
    }

    private String parseSpelKey(String[] paramNames, Object[] args, String spelExpr) {
        ExpressionParser parser = new SpelExpressionParser();
        StandardEvaluationContext ctx = new StandardEvaluationContext();
        for (int i = 0; i < paramNames.length; i++) ctx.setVariable(paramNames[i], args[i]);
        return parser.parseExpression(spelExpr).getValue(ctx, String.class);
    }
}
```

### DistributedLock annotation

```java
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface DistributedLock {
    String key();               // SpEL expression: "'lock:collector:' + #source"
    long leaseTime() default 5000L;  // ms
    long waitTime() default 3000L;   // ms
}
```

Usage examples:

```java
@DistributedLock(key = "'lock:resume-analysis:' + #userId + ':' + #resumeId")
public void analyzeResume(Long userId, String resumeId) { ... }

@DistributedLock(key = "'lock:collector:' + #source")
public CollectorDto.RunResponse run(JobSource source, boolean force) { ... }

@DistributedLock(key = "'lock:github-sync:' + #userId")
public GithubDto.SyncResponse sync(Long userId) { ... }
```

### LockManager / RedisLockManager

```java
public interface LockManager {
    boolean acquire(String key, String value, long waitTimeMs, long leaseTimeMs);
    void release(String key, String value);
}

@Component
@RequiredArgsConstructor
public class RedisLockManager implements LockManager {
    private final StringRedisTemplate redisTemplate;

    @Override
    public boolean acquire(String key, String value, long waitTimeMs, long leaseTimeMs) {
        long deadline = System.currentTimeMillis() + waitTimeMs;
        while (System.currentTimeMillis() < deadline) {
            Boolean set = redisTemplate.opsForValue()
                .setIfAbsent(key, value, Duration.ofMillis(leaseTimeMs));
            if (Boolean.TRUE.equals(set)) return true;
            Thread.sleep(50);
        }
        return false;
    }

    @Override
    public void release(String key, String value) {
        String stored = redisTemplate.opsForValue().get(key);
        if (value.equals(stored)) redisTemplate.delete(key);
        // Only delete if value matches to prevent releasing another owner's lock
    }
}
```

---

## 5. Enum Design and Serialization

### Status enums (state machine)

Used for domain lifecycle: `ResumeStatus`, `JobStatus`, `MatchStatus`, `CollectionRunStatus`.

Rules:
- Have a `isTerminal()` or `canTransitionTo(Next)` method when transitions matter.
- Example: `ResumeStatus.FAILED.canRetry()` returns true/false.

```java
public enum ResumeStatus {
    UPLOADED, ANALYZING, ANALYZED, FAILED;

    public boolean isAnalyzed() { return this == ANALYZED; }
    public boolean isFailed() { return this == FAILED; }
}
```

### Type enums (classification)

Used for domain types: `EmploymentType`, `RemoteType`, `ExperienceLevel`, `RoleCategory`, `JobSource`.

No behavior methods needed. They are classification values.

### Serialization policy

Use Jackson default (`name()`) for all enums — no custom `@JsonValue`.

For request DTOs, use `@JsonCreator` `fromValue` method only when the external source (API response from Greenhouse, etc.) uses different naming:

```java
public enum EmploymentType {
    FULL_TIME, PART_TIME, CONTRACT, INTERNSHIP, UNKNOWN;

    @JsonCreator
    public static EmploymentType fromValue(String value) {
        if (value == null) return UNKNOWN;
        return switch (value.toUpperCase().replace("-", "_").replace(" ", "_")) {
            case "FULL_TIME", "FULLTIME", "FULL-TIME" -> FULL_TIME;
            case "INTERNSHIP", "INTERN" -> INTERNSHIP;
            default -> UNKNOWN;
        };
    }
}
```

### Unknown value policy

All external-facing type enums must have `UNKNOWN` as a safe default.

When deserializing unknown enum values:

```yaml
spring:
  jackson:
    deserialization:
      read-unknown-enum-values-as-null: true
```

Or use `@JsonEnumDefaultValue` on the `UNKNOWN` constant:

```java
@JsonEnumDefaultValue
UNKNOWN;
```

### Request DTO enum validation

Never accept raw strings for enum fields in request DTOs. Use the enum type directly:

```java
public record JobSearchRequest(
    @Valid RoleCategory roleCategory,      // null allowed = all categories
    @Valid EmploymentType employmentType,
    String keyword
) {}
```

If the value is invalid, `HttpMessageNotReadableException` is thrown and handled by `GlobalExceptionHandler`.

### Enum in ErrorCode

`ErrorCode` enum carries HTTP status:

```java
public enum ErrorCode {
    RESUME_NOT_FOUND("C002", "이력서를 찾을 수 없습니다.", HttpStatus.NOT_FOUND),
    ...;

    private final String code;
    private final String message;
    private final HttpStatus httpStatus;

    ErrorCode(String code, String message, HttpStatus httpStatus) {
        this.code = code;
        this.message = message;
        this.httpStatus = httpStatus;
    }

    public String getCode() { return code; }
    public String getMessage() { return message; }
    public HttpStatus getHttpStatus() { return httpStatus; }
}
```

`DomainException` carries `ErrorCode` and an optional detail message:

```java
public class DomainException extends RuntimeException {
    private final ErrorCode errorCode;

    public DomainException(ErrorCode errorCode) {
        super(errorCode.getMessage());
        this.errorCode = errorCode;
    }

    public DomainException(ErrorCode errorCode, String detailMessage) {
        super(detailMessage);  // detailMessage overrides default message
        this.errorCode = errorCode;
    }

    public ErrorCode getErrorCode() { return errorCode; }
}
```

---

## 6. Public vs Protected Endpoint Matrix

| Path | Auth Required | Note |
|---|---|---|
| `POST /api/v1/auth/signup` | No | |
| `POST /api/v1/auth/login` | No | |
| `POST /api/v1/auth/reissue` | No (refresh cookie) | |
| `POST /api/v1/auth/logout` | Yes | |
| `GET /api/v1/users/me` | Yes | |
| `PATCH /api/v1/users/me` | Yes | |
| `DELETE /api/v1/users/me` | Yes | Soft-delete |
| `GET /api/v1/resumes` | Yes | |
| `POST /api/v1/resumes` | Yes | |
| `GET /api/v1/jobs` | Yes | |
| `GET /api/v1/jobs/{id}` | Yes | |
| `GET /api/v1/candidates/me/graph` | Yes | |
| `PATCH /api/v1/candidates/me/preferences` | Yes | |
| `GET /api/v1/advisor/dashboard` | Yes | |
| `GET /api/v1/advisor/reports` | Yes | |
| `POST /api/v1/advisor/reports` | Yes | Async trigger |
| `GET /api/v1/notifications` | Yes | |
| `GET /api/v1/taxonomy/skills` | Yes | |
| `POST /internal/**` | IP restricted | Internal only |
| `GET /actuator/health` | No | |
| `GET /actuator/metrics` | IP restricted | |

---

## 7. Security Test Patterns

### Controller Tests (@WebMvcTest)

`@WebMvcTest` loads the Spring MVC layer only. `JwtAuthenticationFilter` is a servlet `Filter`, not a Spring MVC interceptor, so it **does not run** in `@WebMvcTest` slices.

Instead, the test must manually set `UserContext` via a custom `MockMvc` `RequestPostProcessor` or set the `X-User-Id` header when `app.security.enabled=false`.

**Preferred pattern — MockMvc RequestPostProcessor:**

```java
// test/support/SecurityTestSupport.java
public class SecurityTestSupport {

    public static RequestPostProcessor withUser(Long userId) {
        return request -> {
            UserContext.setUserId(userId);
            return request;
        };
    }
}
```

Usage:

```java
@WebMvcTest(ResumeController.class)
class ResumeControllerTest {

    @Autowired MockMvc mockMvc;

    @Test
    void listResumes_returnsOk() throws Exception {
        mockMvc.perform(get("/api/v1/resumes")
                .with(withUser(42L)))
            .andExpect(status().isOk());
    }
}
```

**Alternative — X-User-Id header (requires `application-test.yml` with `app.security.enabled=false`):**

```java
mockMvc.perform(get("/api/v1/resumes")
        .header("X-User-Id", "42"))
    .andExpect(status().isOk());
```

### Integration Tests (@SpringBootTest)

Use `application-test.yml` which sets `app.security.enabled=false`. Provide `X-User-Id` header in RestAssured/MockMvc requests.

```yaml
# application-test.yml (already present in spec 03)
app:
  security:
    enabled: false
```

```java
given()
    .header("X-User-Id", "42")
    .when()
    .get("/api/v1/resumes")
    .then()
    .statusCode(200);
```

### Testing 401 / 403 Responses

To test authentication failure in `@WebMvcTest`, do **not** call `withUser(...)` — let `CurrentUserArgumentResolver` throw `UNAUTHORIZED`:

```java
@Test
void listResumes_withoutAuth_returns401() throws Exception {
    // UserContext is empty — CurrentUserArgumentResolver throws DomainException(UNAUTHORIZED)
    mockMvc.perform(get("/api/v1/resumes"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("E002"));
}
```

To test `403 FORBIDDEN`, call `withUser(...)` with a userId that does not own the resource, and verify `GlobalExceptionHandler` maps `AccessDeniedException` → `E003`.

### Rule

Never use `@WithMockUser` (Spring Security test annotation) — CareerOS does not use Spring Security's `Authentication` object at the service layer. Always use `UserContext` / `X-User-Id` patterns above.

---

## 8. Implementation Checklist

```text
[ ] JwtTokenProvider with HS256, subject=userId, 1h lifetime
[ ] RedisTokenRepository with access (1h) and refresh (7d) key patterns
[ ] JwtAuthenticationFilter: validate -> Redis whitelist check -> MDC setup -> UserContext
[ ] SecurityConfig: permitAll for auth/**, IP restrict internal/**, stateless session
[ ] BCryptPasswordEncoder(10): strength=10, declared in SecurityConfig
[ ] CurrentUser annotation + CurrentUserArgumentResolver registered in WebConfig
[ ] GlobalExceptionHandler: 9 exception types, all include traceId
[ ] LoggingAspect: arg count only (no PII), traceId in all log lines
[ ] DistributedLockAspect: SpEL key parsing, acquire/release with value check
[ ] Enum UNKNOWN defaults for all external-facing type enums
[ ] ErrorCode complete with (code, message, HttpStatus):
    Common: S000, E001-E004, E502, E999
    Candidate & Resume: C001-C008
        C001 CANDIDATE_NOT_FOUND (404)
        C002 RESUME_NOT_FOUND (404)
        C003 INVALID_RESUME_STATUS (422)
        C004 INVALID_RESUME_FORMAT (400)
        C005 RESUME_TOO_LARGE (400)
        C006 FILE_STORAGE_FAILED (500)
        C007 CANDIDATE_GRAPH_SOURCE_REQUIRED (422)
        C008 RESUME_ANALYSIS_FAILED (422)
    GitHub: G001-G003
        G001 GITHUB_NOT_CONNECTED (404)
        G002 GITHUB_SYNC_NOT_FOUND (404)
        G003 GITHUB_SYNC_FAILED (422)
    Job: J001-J004
        J001 JOB_NOT_FOUND (404)
        J002 JOB_SOURCE_NOT_SUPPORTED (400)
        J003 JOB_COLLECTION_FAILED (502)
        J004 JOB_NORMALIZATION_FAILED (422)
    Match: M001-M003
        M001 MATCH_NOT_FOUND (404)
        M002 CANDIDATE_GRAPH_NOT_READY (422)
        M003 MATCH_CALCULATION_FAILED (422)
    Advisor: A001-A002
        A001 ADVISOR_REPORT_NOT_FOUND (404)
        A002 ADVISOR_REPORT_GENERATION_FAILED (422)
    System: SYS001-SYS003
        SYS001 REDIS_SYNC_ERROR (500)
        SYS002 AI_CALL_FAILED (502) — used by AiCallException handler in GlobalExceptionHandler
        SYS003 SOURCE_RATE_LIMITED (429)
[ ] DomainException with optional detailMessage override
[ ] ApiResponse with status/code/message/data/traceId fields
[ ] application-local.yml: app.security.enabled=false, X-User-Id fallback
[ ] application-prod.yml: app.security.enabled=true, jwt.secret from env
[ ] SecurityTestSupport.withUser(userId) RequestPostProcessor for @WebMvcTest
[ ] @WithMockUser prohibited: never use Spring Security's @WithMockUser in tests — CareerOS does not use the Authentication object at the service layer; always use UserContext / X-User-Id patterns instead
```
