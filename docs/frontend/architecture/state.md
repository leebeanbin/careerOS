# State Management

🌐 **English** | [한국어](./state.ko.md)

> **Status: WIP** — The frontend client application is planned to be developed in this repository.

---

## Strategy

| State Type | Solution | Rationale |
|---------|--------|------|
| Server State (API Responses) | **TanStack Query v5** | Out-of-the-box caching, revalidation, and optimistic updates. |
| Global UI State | **Zustand** | Lightweight, avoids React Context rendering performance issues. |
| Form State | **React Hook Form** | Uncontrolled components for maximum rendering speed. |
| URL-Derived State | `useSearchParams` | Filters and pagination state are persisted in the URL for shareability. |

---

## TanStack Query Key Convention

```ts
// Match listings
queryKey: ['matches']

// Job search (with filter arguments)
queryKey: ['jobs', { keyword, country, roleCategory, cursor }]

// Job detail details
queryKey: ['jobs', jobId]

// User profile details
queryKey: ['me']
```

Default `staleTime`: **30 seconds**.
Matches listing queries are aligned with backend cache policies and set to **60 seconds**.

---

## Zustand Store Blueprints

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

## Cursor Pagination Integration

Uses TanStack Query's `useInfiniteQuery`:

```ts
useInfiniteQuery({
  queryKey: ['jobs', filters],
  queryFn: ({ pageParam }) => fetchJobs({ ...filters, cursor: pageParam }),
  getNextPageParam: (last) => last.nextCursor ?? undefined,
})
```

---

[◀ Previous (Page Routing)](routing.md) | [Next (Design System Tokens) ▶](../design-system/tokens.md)
