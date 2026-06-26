# Page Routing

🌐 **English** | [한국어](./routing.ko.md)

> **Status: WIP** — The frontend client application is planned to be co-located and developed in this repository.  
> Tech Stack: Next.js 15 (App Router), TypeScript

---

## Route Layout (Planned)

```
app/
├── (public)/
│   ├── page.tsx              → /         (Landing Page)
│   ├── login/page.tsx        → /login
│   └── signup/page.tsx       → /signup
│
├── (auth)/                   → Authentication Required (Middleware checks)
│   ├── dashboard/page.tsx    → /dashboard
│   │
│   ├── jobs/
│   │   ├── page.tsx          → /jobs          (Job Search)
│   │   └── [jobId]/page.tsx  → /jobs/:jobId   (Job Details)
│   │
│   ├── matches/
│   │   ├── page.tsx          → /matches       (Match Listings)
│   │   └── [matchId]/page.tsx → /matches/:matchId
│   │
│   ├── resume/
│   │   └── page.tsx          → /resume        (Resume Management)
│   │
│   ├── github/
│   │   └── page.tsx          → /github        (GitHub Connect/Sync)
│   │
│   └── settings/
│       └── page.tsx          → /settings      (Preferences, Account)
│
└── api/                      → Next.js API Routes (OAuth callbacks, etc.)
    └── auth/callback/route.ts → /api/auth/callback
```

---

## Authentication Middleware

Verifies JWT credentials stored in HTTP cookies for all routes grouped under `(auth)` inside `middleware.ts`.  
Redirects unauthorized or expired sessions to `/login?redirect=<original-path>`.

---

## OAuth Callback Flow

```
GitHub Authorize → /api/auth/callback?code=xxx
  └── POST /api/v1/github/connect/oauth { code }
        └── On Success → Redirect back to the `/github` page
```

---

[◀ Previous (Frontend Index Spec)](../README.md) | [Next (State Management) ▶](state.md)
