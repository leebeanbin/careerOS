# UI Components

🌐 **English** | [한국어](./components.ko.md)

> **Status: WIP** — The frontend client application is planned to be developed in this repository.  
> Target Folder: `src/frontend/components/`

---

## Core Components

### MatchScoreBadge

Displays matching fitness scores in a color-coded badge.

```tsx
<MatchScoreBadge score={87} stale={false} />
// → Green Badge "87%"

<MatchScoreBadge score={72} stale={true} />
// → Gray Badge "72% (Recalculating)"
```

| Score Range | Theme Color Variable | Condition / Classification |
|-------|------|------|
| 85+ | `--color-match-strong` (Green) | Strong Match |
| 70–84 | `--color-match-good` (Light Green) | Good Match |
| 50–69 | `--color-match-medium` (Yellow) | Partial Match |
| <50 | `--color-match-weak` (Gray) | Weak Match |

---

### JobCard

Displays brief details of a scraped job listing.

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

Wrapper for cursor-based infinite scrolling.

```tsx
<CursorList
  query={jobsQuery}
  renderItem={(job) => <JobCard {...job} />}
  emptyMessage="No search results found."
/>
```

Automatically fetches subsequent pages via `useInfiniteQuery` triggered by `IntersectionObserver`.

---

### ScoreBreakdownChart

Displays a visual radar chart showing the match breakdown weights on the match details page.

```tsx
<ScoreBreakdownChart breakdown={{
  skillScore: 42,
  evidenceScore: 18.5,
  roleScore: 10,
  preferenceScore: 9,
  freshnessScore: 7.9
}} />
```

Library dependency: Recharts (`RadarChart` component).

---

### ResumeUploader

Drag-and-drop uploader for PDF resume files.

- Maximum size threshold: 10MB, strictly restricts file types to PDF.
- Displays progress bar and upload state.
- Throws error toast upon validation failures.

---

[◀ Previous (Design System Tokens)](tokens.md) | [Main Index](../../README.md) | [Next (Decision Log Index) ▶](../../decision-log/README.md)
