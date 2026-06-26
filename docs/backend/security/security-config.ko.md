# CareerOS 보안 설정

🌐 [English](./security-config.md) | **한국어**

## 보안 레이어 구조

```
HTTP 요청
  └─ IP 접근 제어 (/actuator/**, /internal/**)
      └─ CORS 검증 (corsConfigurationSource)
          └─ JwtAuthenticationFilter
              └─ Spring Security 인가 (@EnableMethodSecurity)
                  └─ 비즈니스 로직
```

---

## 엔드포인트 접근 제어

`SecurityConfig.filterChain()`:

| 패턴 | 정책 | 비고 |
|------|------|------|
| `/api/v1/auth/**` | `permitAll()` | 로그인·회원가입 |
| `/actuator/health` | `permitAll()` | K8s 헬스체크 |
| `/actuator/**` | 127.0.0.1 또는 ::1 전용 | IP 화이트리스트 |
| `/internal/**` | 127.0.0.1 또는 ::1 전용 | 서비스 내부 API |
| 나머지 | JWT 필수 | `anyRequest().authenticated()` |

IP 제한 구현:
```java
new WebExpressionAuthorizationManager(
    "hasIpAddress('127.0.0.1') or hasIpAddress('0:0:0:0:0:0:0:1')"
)
```

IPv4 loopback + IPv6 loopback 모두 허용. 외부 프록시(nginx) 뒤에 배포 시 `X-Forwarded-For`는 무시됨 — 실제 소켓 주소만 검사.

> [!IMPORTANT]
> **루프백 IP 제한 및 리버스 프록시**: `/actuator/**` 및 `/internal/**`는 루프백 IP(`127.0.0.1`, `::1`)를 통한 로컬 호출만 허용합니다. 만약 AWS ALB 등의 외부 프록시를 통해 본 요청이 유입될 경우, `X-Forwarded-For` 헤더 변조 위협이 존재하므로 오직 소켓 연결의 실제 출발지 IP(Remote Address)만을 기준으로 검사하여 외부 유입을 원천 차단합니다.

---

## CORS 설정

환경변수 `APP_SECURITY_CORS_ORIGINS`로 운영 도메인 주입. 미설정 시 `http://localhost:5173` (프론트 개발 서버).

```java
config.setAllowedOriginPatterns(List.of(corsAllowedOrigins));
config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
config.setAllowedHeaders(List.of("*"));
config.setAllowCredentials(true);
```

`setAllowedOriginPatterns`로 와일드카드 패턴 지원 (`*.careeros.io` 등). `setAllowedOrigins`는 credentials=true와 함께 `*` 사용 불가 — Patterns로 우회.

---

## JWT 인증 필터

`JwtAuthenticationFilter` (`UsernamePasswordAuthenticationFilter` 앞에 삽입):

1. `Authorization: Bearer <token>` 헤더 추출
2. JWT 서명 검증 + 만료 확인
3. `SecurityContextHolder`에 `UsernamePasswordAuthenticationToken` 세팅
4. 검증 실패 시 다음 필터로 통과 → 인가 단계에서 403

세션 없음: `SessionCreationPolicy.STATELESS` — JWT 자체가 인증 상태 전부.

---

## 패스워드 암호화

```java
@Bean
public PasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder(10);
}
```

BCrypt strength=10: 해시 생성 약 100ms. 브루트포스 비용 대비 UX 영향 없는 균형점.

---

## GitHub 토큰 암호화 (AES-256-GCM)

`AesTokenEncryptor` — GitHub OAuth Access Token을 DB에 저장할 때 암호화.

| 항목 | 값 |
|------|----|
| 알고리즘 | AES/GCM/NoPadding |
| 키 길이 | 256-bit (32 bytes UTF-8 문자열) |
| IV | 12 bytes (SecureRandom, 암호화마다 새로 생성) |
| 인증 태그 | 128-bit |
| 저장 형식 | Base64(IV[12] + Ciphertext + GCM Tag) |

```java
// 복호화
byte[] combined = Base64.decode(stored);
byte[] iv = combined[0..11];
byte[] ciphertext = combined[12..];
```

GCM 모드: CBC와 달리 인증 태그가 포함되어 **변조 감지** 가능. IV를 암호문 앞에 붙여 저장하므로 별도 컬럼 불필요.

**환경변수:** `APP_GITHUB_TOKEN_ENCRYPTION_KEY` — 반드시 정확히 32 bytes. 짧으면 앱 기동 시 `IllegalArgumentException` 발생.

> [!WARNING]
> **AES 암호 키 관리 주의사항**: `APP_GITHUB_TOKEN_ENCRYPTION_KEY`는 반드시 정확히 32바이트(256비트) 길이의 키로 생성 및 관리되어야 합니다. 암호 키가 유출되거나 변경될 경우, 기존에 연동된 모든 후보자의 GitHub OAuth 토큰 복호화가 실패하게 되므로 키 유출 방지와 버전 관리에 극도로 주의해야 합니다.

---

## 환경변수 체크리스트

| 변수 | 설명 | 예시 |
|------|------|------|
| `APP_SECURITY_CORS_ORIGINS` | 허용 Origin | `https://careeros.io` |
| `APP_GITHUB_TOKEN_ENCRYPTION_KEY` | AES-256 키 (32 chars) | `32-char-secret-key-here!!!!!!` |
| `APP_JWT_SECRET` | JWT 서명 비밀키 | — |
| `APP_JWT_EXPIRATION_MS` | JWT 만료 ms | `86400000` (24h) |

---

[◀ 이전](../../playbooks/github-sync-stuck.ko.md) | [메인 인덱스](../../README.ko.md) | [다음 (백엔드 API 인덱스) ▶](../README.ko.md)
