# CareerOS Security Configuration

🌐 **English** | [한국어](./security-config.ko.md)

## Security Layer Architecture

```
HTTP Request
  └─ IP Access Control (/actuator/**, /internal/**)
      └─ CORS Verification (corsConfigurationSource)
          └─ JwtAuthenticationFilter
              └─ Spring Security Authorization (@EnableMethodSecurity)
                  └─ Business Logic
```

---

## 2. Endpoint Access Control

`SecurityConfig.filterChain()`:

| Pattern | Policy | Notes |
|------|------|------|
| `/api/v1/auth/**` | `permitAll()` | Login & Sign-up |
| `/actuator/health` | `permitAll()` | K8s health check |
| `/actuator/**` | Allowed for 127.0.0.1 or ::1 | IP Allowlist |
| `/internal/**` | Allowed for 127.0.0.1 or ::1 | Internal APIs |
| All other paths | JWT Required | `anyRequest().authenticated()` |

IP Restriction Implementation:
```java
new WebExpressionAuthorizationManager(
    "hasIpAddress('127.0.0.1') or hasIpAddress('0:0:0:0:0:0:0:1')"
)
```

Allows both IPv4 loopback and IPv6 loopback. If deployed behind a reverse proxy (e.g. Nginx), the `X-Forwarded-For` header is ignored — it inspects only the physical remote socket address.

> [!IMPORTANT]
> **Reverse Proxy & Loopback Restrictions**: Access to `/actuator/**` and `/internal/**` endpoints is strictly confined to loopback addresses (`127.0.0.1`, `::1`). When deployed behind reverse proxies like AWS ALB, the `X-Forwarded-For` header can be forged. Therefore, the filter verifies only the socket's Remote Address to prevent external ingress.

---

## 3. CORS Configuration

Allowed production domains are injected via the `APP_SECURITY_CORS_ORIGINS` environment variable. If omitted, defaults to `http://localhost:5173` (Frontend dev server origin).

```java
config.setAllowedOriginPatterns(List.of(corsAllowedOrigins));
config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
config.setAllowedHeaders(List.of("*"));
config.setAllowCredentials(true);
```

Allows wildcard patterns (e.g. `*.careeros.io`) using `setAllowedOriginPatterns`. Note that `setAllowedOrigins` does not allow `*` when `credentials` is set to `true`, which is why patterns are used as a bypass.

---

## 4. JWT Authentication Filter

JwtAuthenticationFilter (Inserted before UsernamePasswordAuthenticationFilter):

1. Extract the `Authorization: Bearer <token>` header.
2. Verify the cryptographic signature and expiration of the JWT.
3. Populate the Spring Security context (`SecurityContextHolder`) with a `UsernamePasswordAuthenticationToken`.
4. If verification fails, let the request proceed to the next filter — causing a 403 Forbidden in the final authorization stage.

Stateless sessions: `SessionCreationPolicy.STATELESS` — the JWT itself encapsulates the entire authentication state.

---

## 5. Password Encryption

```java
@Bean
public PasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder(10);
}
```

BCrypt strength=10: Cryptographic hash generation takes approximately 100ms. This provides a balance between brute-force resistance and UX latency.

---

## 6. GitHub Token Encryption (AES-256-GCM)

AesTokenEncryptor — Cryptographically encrypts the GitHub OAuth access token before saving it to MongoDB.

| Config Parameter | Value |
|------|----|
| Algorithm | AES/GCM/NoPadding |
| Key Length | 256-bit (32 bytes UTF-8 string) |
| IV | 12 bytes (SecureRandom generated fresh per encryption) |
| Authentication Tag | 128-bit |
| Storage Format | Base64(IV[12] + Ciphertext + GCM Tag) |

```java
// Decryption
byte[] combined = Base64.decode(stored);
byte[] iv = combined[0..11];
byte[] ciphertext = combined[12..];
```

GCM Mode: Unlike CBC mode, GCM includes an authentication tag which provides **tamper detection**. The IV is prepended to the ciphertext, avoiding the need for a separate database column.

**Environment Variable:** `APP_GITHUB_TOKEN_ENCRYPTION_KEY` — MUST be exactly 32 bytes. Any other length will cause an `IllegalArgumentException` on application startup.

> [!WARNING]
> **Cryptographic Key Lifetime & Secrets Management**: The secret key `APP_GITHUB_TOKEN_ENCRYPTION_KEY` must remain exactly 32 bytes (256-bit key). If this key is lost, rotated incorrectly, or compromised, all encrypted GitHub OAuth tokens in MongoDB will fail to decrypt, disabling repository sync operations for existing users. Keep the key secure using AWS Secrets Manager.

---

## 7. Environment Variables Checklist

| Variable | Description | Example |
|------|------|------|
| `APP_SECURITY_CORS_ORIGINS` | Allowed CORS origins | `https://careeros.io` |
| `APP_GITHUB_TOKEN_ENCRYPTION_KEY` | AES-256 Secret Key (32 characters) | `32-char-secret-key-here!!!!!!` |
| `APP_JWT_SECRET` | JWT Sign Secret Key | — |
| `APP_JWT_EXPIRATION_MS` | JWT expiration in ms | `86400000` (24h) |

---

[◀ Previous](../../playbooks/github-sync-stuck.md) | [Main Index](../../README.md) | [Next (Backend API Index) ▶](../README.md)
