# Auth & User API Reference

🌐 **English** | [한국어](./auth.ko.md)

Base URL: `/api/v1`

---

## Auth (`/api/v1/auth`)

| Method | Endpoint | Status | Auth | Description |
|--------|----------|--------|------|-------------|
| POST | `/auth/signup` | 201 | — | Sign up a new user. Body: `{email, password, name}` |
| POST | `/auth/login` | 200 | — | Login. Response: `{accessToken, userId}` + `Set-Cookie: refreshToken` (httpOnly, 7d) |
| POST | `/auth/reissue` | 200 | Cookie | Reissue access token and rotate refresh token using current refresh token |
| POST | `/auth/logout` | 200 | JWT | Invalidate tokens in Redis and send empty cookies |

---

## User (`/api/v1/users`)

| Method | Endpoint | Status | Auth | Description |
|--------|----------|--------|------|-------------|
| GET | `/users/me` | 200 | USER | Get current user's profile |
| PATCH | `/users/me` | 200 | USER | Update profile. Body: `{name?, profileImageUrl?}` |
| DELETE | `/users/me` | 200 | USER | Soft-delete user account and invalidate tokens. Response: `{message: "Account deactivated."}` |
| GET | `/users/` | 200 | ADMIN | Get cursor-paginated list of users. Query: `keyword, status, cursor, size` |
| GET | `/users/{userId}` | 200 | ADMIN | Get specific user details |
| PATCH | `/users/{userId}/role` | 200 | ADMIN | Change user role. Body: `{role: USER\|ADMIN}` |
| PATCH | `/users/{userId}/status` | 200 | ADMIN | Change user status. Body: `{status: ACTIVE\|DEACTIVATED}` |

---

## Response Envelope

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

[◀ Previous (Backend API Index)](../README.md) | [Main Index](../../README.md) | [Next (Candidate API Reference) ▶](candidate.md)
