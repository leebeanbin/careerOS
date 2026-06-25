# UI Components

> **Status: WIP** — 프론트엔드는 이 레포에 함께 구현 예정입니다.  
> 구현 위치: `src/frontend/components/`

---

## 핵심 컴포넌트

### MatchScoreBadge

매칭 점수를 색상 배지로 표시합니다.

```tsx
<MatchScoreBadge score={87} stale={false} />
// → 녹색 배지 "87%"

<MatchScoreBadge score={72} stale={true} />
// → 회색 배지 "72% (갱신 중)"
```

| score | 색상 | 임계 |
|-------|------|------|
| 85+ | `--color-match-strong` (녹색) | Strong Match |
| 70–84 | `--color-match-good` (연두) | Good Match |
| 50–69 | `--color-match-medium` (황색) | Partial Match |
| <50 | `--color-match-weak` (회색) | Weak Match |

---

### JobCard

공고 검색 결과 카드입니다.

```tsx
<JobCard
  jobId="job-xyz"
  title="Backend Engineer"
  company="Acme Corp"
  country="KR"
  remoteType="HYBRID"
  matchScore={87}
  postedAt="2026-06-20T00:00:00Z"
/>
```

---

### CursorList

커서 기반 무한 스크롤 래퍼입니다.

```tsx
<CursorList
  query={jobsQuery}
  renderItem={(job) => <JobCard {...job} />}
  emptyMessage="검색 결과가 없습니다."
/>
```

내부적으로 `useInfiniteQuery` + `IntersectionObserver`로 자동 다음 페이지 로드.

---

### ScoreBreakdownChart

매칭 상세 페이지의 레이더 차트입니다.

```tsx
<ScoreBreakdownChart breakdown={{
  skillScore: 42,
  evidenceScore: 18.5,
  roleScore: 10,
  preferenceScore: 9,
  freshnessScore: 7.9
}} />
```

라이브러리: Recharts (RadarChart)

---

### ResumeUploader

PDF 드래그앤드롭 업로드 컴포넌트입니다.

- 최대 10MB, PDF만 허용
- 업로드 진행률 표시
- 초과 시 에러 토스트

---

> 토큰: [tokens.md](tokens.md)  
> 라우팅: [../architecture/routing.md](../architecture/routing.md)
