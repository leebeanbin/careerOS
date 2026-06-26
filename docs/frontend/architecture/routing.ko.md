# 페이지 라우팅 (Page Routing)

🌐 [English](./routing.md) | **한국어**

> **구현 상황: 작업 진행 중 (WIP)** — 프론트엔드 프로젝트는 이 레포지토리 내부에 공존하여 구현될 예정입니다.  
> 핵심 기술: Next.js 15 (App Router), TypeScript

---

## 라우트 패키지 구성 구조 (예정)

```
app/
├── (public)/
│   ├── page.tsx              → /         (랜딩 페이지)
│   ├── login/page.tsx        → /login
│   └── signup/page.tsx       → /signup
│
├── (auth)/                   → 로그인 인증 필수 영역 (미들웨어 처리)
│   ├── dashboard/page.tsx    → /dashboard
│   │
│   ├── jobs/
│   │   ├── page.tsx          → /jobs          (공고 검색 페이지)
│   │   └── [jobId]/page.tsx  → /jobs/:jobId   (공고 상세 보기)
│   │
│   ├── matches/
│   │   ├── page.tsx          → /matches       (매칭 결과 목록)
│   │   └── [matchId]/page.tsx → /matches/:matchId
│   │
│   ├── resume/
│   │   └── page.tsx          → /resume        (이력서 관리)
│   │
│   ├── github/
│   │   └── page.tsx          → /github        (GitHub 계정 연결 및 동기화)
│   │
│   └── settings/
│       └── page.tsx          → /settings      (취업 선호 설정, 계정 관리)
│
└── api/                      → Next.js API Routes (OAuth 로그인 콜백 수집 등)
    └── auth/callback/route.ts → /api/auth/callback
```

---

## 로그인 인증 미들웨어 (Authentication Middleware)

`middleware.ts`에서 `(auth)` 라우팅 그룹 경로에 탑재된 모든 요청을 가로채 HTTP 쿠키 내의 JWT 서명을 검증합니다.  
인증 세션이 유실되거나 만료된 요청은 즉시 `/login?redirect=<원래 이동하려던 경로>` 경로로 안내 리다이렉트합니다.

---

## OAuth 콜백 처리 프로세스

```
GitHub 인증 인가 → /api/auth/callback?code=xxx
  └── 백엔드 API 요청: POST /api/v1/github/connect/oauth { code }
        └── 호출 성공 시 → 클라이언트의 `/github` 환경설정 페이지로 최종 리다이렉트
```

---

[◀ 이전 (프론트엔드 명세서 인덱스)](../README.ko.md) | [다음 (상태 관리 명세) ▶](state.ko.md)
