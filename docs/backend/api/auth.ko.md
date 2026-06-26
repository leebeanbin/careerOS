# 인증 및 사용자 API 명세서

🌐 [English](./auth.md) | **한국어**

기본 URL: `/api/v1`

---

## 인증 (`/api/v1/auth`)

| HTTP 메서드 | 엔드포인트 | 상태코드 | 인증 필요 | 설명 |
|--------|----------|--------|------|-------------|
| POST | `/auth/signup` | 201 | — | 회원가입. Body: `{email, password, name}` |
| POST | `/auth/login` | 200 | — | 로그인. 응답: `{accessToken, userId}` + `Set-Cookie: refreshToken` (httpOnly, 7일) |
| POST | `/auth/reissue` | 200 | Cookie | 리프레시 토큰으로 액세스 토큰 및 신규 리프레시 토큰 재발급 |
| POST | `/auth/logout` | 200 | JWT | Redis 토큰 만료 처리 및 빈 리프레시 토큰 쿠키 전송 |

---

## 사용자 관리 (`/api/v1/users`)

| HTTP 메서드 | 엔드포인트 | 상태코드 | 인증 필요 | 설명 |
|--------|----------|--------|------|-------------|
| GET | `/users/me` | 200 | USER | 내 프로필 정보 조회 |
| PATCH | `/users/me` | 200 | USER | 내 프로필 정보 수정. Body: `{name?, profileImageUrl?}` |
| DELETE | `/users/me` | 200 | USER | 계정 소프트 삭제(비활성화) 및 토큰 강제 만료. 응답: `{message: "계정이 비활성화되었습니다."}` |
| GET | `/users/` | 200 | ADMIN | 사용자 전체 목록 조회 (커서). 쿼리: `keyword, status, cursor, size` |
| GET | `/users/{userId}` | 200 | ADMIN | 특정 사용자 단건 정보 조회 |
| PATCH | `/users/{userId}/role` | 200 | ADMIN | 사용자 권한 변경. Body: `{role: USER\|ADMIN}` |
| PATCH | `/users/{userId}/status` | 200 | ADMIN | 사용자 계정 상태 제어. Body: `{status: ACTIVE\|DEACTIVATED}` |

---

## 응답 Envelope 포맷

모든 엔드포인트는 아래의 `ApiResponse<T>` 규격을 반환합니다:

```json
{
  "success": true,
  "data": { ... },
  "message": "..."
}
```

에러 응답 시에는 세부 예외 코드를 나타내는 `errorCode` 및 필드 검증 오류를 설명하는 `errors` 객체가 포함됩니다.

---

[◀ 이전 (백엔드 API 인덱스)](../README.ko.md) | [메인 인덱스](../../README.ko.md) | [다음 (후보자 API 레퍼런스) ▶](candidate.ko.md)
