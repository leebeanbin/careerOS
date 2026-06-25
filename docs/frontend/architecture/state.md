# State Management

> **Status: WIP** — 프론트엔드는 이 레포에 함께 구현 예정입니다.

---

## 전략

| 상태 유형 | 솔루션 | 이유 |
|---------|--------|------|
| 서버 데이터 (API 응답) | **TanStack Query v5** | 캐싱, 재검증, 낙관적 업데이트 |
| 전역 UI 상태 | **Zustand** | 경량, Context hell 방지 |
| 폼 상태 | **React Hook Form** | 비제어 컴포넌트, 성능 |
| URL 파생 상태 | `useSearchParams` | 필터, 페이지네이션은 URL에 유지 |

---

## TanStack Query 키 컨벤션

```ts
// 매칭 목록
queryKey: ['matches']

// 공고 검색 (필터 포함)
queryKey: ['jobs', { keyword, country, roleCategory, cursor }]

// 공고 상세
queryKey: ['jobs', jobId]

// 내 프로필
queryKey: ['me']
```

Stale-time 기본값: **30초**. 매칭 목록은 백엔드 캐시와 동기화하므로 **60초**.

---

## Zustand 스토어

```ts
// auth store
interface AuthStore {
  userId: number | null
  accessToken: string | null
  setAuth: (userId: number, token: string) => void
  clear: () => void
}

// notification store
interface NotificationStore {
  unreadCount: number
  setUnreadCount: (n: number) => void
}
```

---

## 커서 페이지네이션

TanStack Query `useInfiniteQuery` 사용:

```ts
useInfiniteQuery({
  queryKey: ['jobs', filters],
  queryFn: ({ pageParam }) => fetchJobs({ ...filters, cursor: pageParam }),
  getNextPageParam: (last) => last.nextCursor ?? undefined,
})
```

---

> 라우팅: [routing.md](routing.md)  
> 디자인 시스템: [../design-system/tokens.md](../design-system/tokens.md)
