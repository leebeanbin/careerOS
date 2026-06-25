# Page Routing

> **Status: WIP** — 프론트엔드는 이 레포에 함께 구현 예정입니다.  
> 기술 스택: Next.js 15 (App Router), TypeScript

---

## 라우트 구조 (예정)

```
app/
├── (public)/
│   ├── page.tsx              → /         (랜딩)
│   ├── login/page.tsx        → /login
│   └── signup/page.tsx       → /signup
│
├── (auth)/                   → 인증 필요 (middleware 처리)
│   ├── dashboard/page.tsx    → /dashboard
│   │
│   ├── jobs/
│   │   ├── page.tsx          → /jobs          (공고 검색)
│   │   └── [jobId]/page.tsx  → /jobs/:jobId   (공고 상세)
│   │
│   ├── matches/
│   │   ├── page.tsx          → /matches       (매칭 목록)
│   │   └── [matchId]/page.tsx → /matches/:matchId
│   │
│   ├── resume/
│   │   └── page.tsx          → /resume        (이력서 관리)
│   │
│   ├── github/
│   │   └── page.tsx          → /github        (GitHub 연결/동기화)
│   │
│   └── settings/
│       └── page.tsx          → /settings      (선호도, 계정)
│
└── api/                      → Next.js API Routes (OAuth callback 등)
    └── auth/callback/route.ts → /api/auth/callback
```

---

## 인증 미들웨어

`middleware.ts`에서 `(auth)` 그룹 경로에 대해 JWT 쿠키 검증.  
만료 시 `/login?redirect=<원래 경로>`로 리다이렉트.

---

## OAuth 콜백 흐름

```
GitHub → /api/auth/callback?code=xxx
  └── POST /api/v1/github/connect/oauth { code }
        └── 성공 → /github 페이지로 리다이렉트
```

---

> 상태 관리: [state.md](state.md)  
> 백엔드 API: [../../backend/api/](../../backend/api/)
