# API Specification: [Domain/Endpoint Group Name]

> [Short description of the API scope]

---

## 📡 Endpoint Overview

| Method | Path | Auth | Roles | Description |
|---|---|---|---|---|
| `GET` | `/api/v1/[path]` | Yes/No | USER/ADMIN | [Describe action] |
| `POST` | `/api/v1/[path]` | Yes/No | USER/ADMIN | [Describe action] |

---

## 📑 Endpoint Details

### 1. `[Method] /api/v1/[path]`
[Brief description of behavior]

#### **Request Headers**
```http
Authorization: Bearer <token>
Content-Type: application/json
```

#### **Request Body**
```json
{
  "field": "value"
}
```

#### **Response (200 OK / 201 Created)**
```json
{
  "status": "SUCCESS",
  "message": "...",
  "data": {
    "field": "value"
  }
}
```

#### **Error Responses**
* **400 Bad Request:** `{ "status": "ERROR", "code": "E400", "message": "Invalid field" }`
* **401 Unauthorized:** `{ "status": "ERROR", "code": "E002", "message": "인증이 필요합니다." }`
* **403 Forbidden:** `{ "status": "ERROR", "code": "E003", "message": "권한이 없습니다." }`
