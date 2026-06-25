# Auth & User API Reference

Base URL: `/api/v1`

---

## Auth (`/api/v1/auth`)

| Method | Endpoint | Status | Auth | Description |
|--------|----------|--------|------|-------------|
| POST | `/auth/signup` | 201 | — | 회원가입. Body: `{email, password, name}` |
| POST | `/auth/login` | 200 | — | 로그인. 응답: `{accessToken, userId}` + `Set-Cookie: refreshToken` (httpOnly, 7d) |
| POST | `/auth/reissue` | 200 | Cookie | refreshToken으로 accessToken + 신규 refreshToken 재발급 |
| POST | `/auth/logout` | 200 | JWT | Redis 토큰 전체 무효화 + 빈 쿠키 전송 |

---

## User (`/api/v1/users`)

| Method | Endpoint | Status | Auth | Description |
|--------|----------|--------|------|-------------|
| GET | `/users/me` | 200 | USER | 내 프로필 조회 |
| PATCH | `/users/me` | 200 | USER | 프로필 수정. Body: `{name?, profileImageUrl?}` |
| DELETE | `/users/me` | 200 | USER | 소프트 삭제 + 토큰 무효화. 응답: `{message: "계정이 비활성화되었습니다."}` |
| GET | `/users/` | 200 | ADMIN | 사용자 목록 (커서). Query: `keyword, status, cursor, size` |
| GET | `/users/{userId}` | 200 | ADMIN | 사용자 단건 조회 |
| PATCH | `/users/{userId}/role` | 200 | ADMIN | 역할 변경. Body: `{role: USER\|ADMIN}` |
| PATCH | `/users/{userId}/status` | 200 | ADMIN | 상태 변경. Body: `{status: ACTIVE\|DEACTIVATED}` |

---

## Response envelope

All endpoints return `ApiResponse<T>`:

```json
{
  "success": true,
  "data": { ... },
  "message": "..."
}
```

Error responses include `errorCode` and `errors` (field-level validation details).

---

> Full flow documentation: [wiki/backend/auth.md](../../../wiki/backend/auth.md)
