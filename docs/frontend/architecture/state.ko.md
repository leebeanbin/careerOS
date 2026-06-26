# 상태 관리 (State Management)

🌐 [English](./state.md) | **한국어**

> **구현 상황: 작업 진행 중 (WIP)** — 프론트엔드 프로젝트는 이 레포지토리 내부에 공존하여 구현될 예정입니다.

---

## 상태 관리 적용 전략

| 데이터 성격 | 관리 프레임워크 | 채택 사유 |
|---------|--------|------|
| 서버 동기화 데이터 (API 응답) | **TanStack Query v5** | 내장 캐싱 정책, 자동 유효성 갱신, 낙관적 업데이트 기능 |
| 전역 UI 상태 | **Zustand** | 가볍고 단순한 스토어, Context API 사용으로 인한 렌더링 낭비 제거 |
| 입력 폼 상태 (Forms) | **React Hook Form** | 비제어 컴포넌트 처리로 불필요한 리렌더링 제거 및 입력 속도 최적화 |
| URL 파생 상태 | `useSearchParams` | 필터링 조건 및 페이지네이션 상태를 URL 주소창에 보존하여 공유 유도 |

---

## TanStack Query 캐시 키 규칙 (Key Convention)

```ts
// 매칭 목록
queryKey: ['matches']

// 공고 검색 (필터 및 페이지네이션 인수 매핑)
queryKey: ['jobs', { keyword, country, roleCategory, cursor }]

// 공고 상세 조회
queryKey: ['jobs', jobId]

// 내 프로필 정보
queryKey: ['me']
```

- 기본 데이터 만료 시간 (`staleTime`): **30초**.
- 적합도 매칭 목록의 경우 백엔드의 Redis 캐시 수명 주기와 균형을 맞추기 위해 **60초**로 조율하여 렌더링을 제어합니다.

---

## Zustand 전역 상태 스토어 설계

```ts
// 사용자 인증 정보 세션 스토어
interface AuthStore {
  userId: number | null
  accessToken: string | null
  setAuth: (userId: number, token: string) => void
  clear: () => void
}

// 실시간 알림 카운트 스토어
interface NotificationStore {
  unreadCount: number
  setUnreadCount: (n: number) => void
}
```

---

## 커서 페이지네이션 연동

TanStack Query의 `useInfiniteQuery`를 연동하여 무한 스크롤 무중단 로딩을 구성합니다:

```ts
useInfiniteQuery({
  queryKey: ['jobs', filters],
  queryFn: ({ pageParam }) => fetchJobs({ ...filters, cursor: pageParam }),
  getNextPageParam: (last) => last.nextCursor ?? undefined,
})
```

---

[◀ 이전 (페이지 라우팅)](routing.ko.md) | [다음 (디자인 시스템 토큰 명세) ▶](../design-system/tokens.ko.md)
