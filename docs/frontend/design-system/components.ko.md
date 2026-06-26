# 공동 UI 컴포넌트 명세

🌐 [English](./components.md) | **한국어**

> **구현 상황: 작업 진행 중 (WIP)** — 프론트엔드 프로젝트는 이 레포지토리 내부에 공존하여 구현될 예정입니다.  
> 코드 구현 위치: `src/frontend/components/`

---

## 핵심 공통 컴포넌트 목록

### MatchScoreBadge (적합도 점수 배지)

매칭 점수의 수준에 따라 다른 색상 테마를 입힌 둥근 배지로 점수를 렌더링합니다.

```tsx
<MatchScoreBadge score={87} stale={false} />
// → 녹색 배지 출력 "87%"

<MatchScoreBadge score={72} stale={true} />
// → 회색 배지 출력 "72% (갱신 중)"
```

| 점수 구간 | 매핑 테마 변수명 | 판정 종류 |
|-------|------|------|
| 85점 이상 | `--color-match-strong` (녹색) | 강력 추천 (Strong Match) |
| 70점 ~ 84점 | `--color-match-good` (연두색) | 추천 (Good Match) |
| 50점 ~ 69점 | `--color-match-medium` (황색) | 보통 (Partial Match) |
| 50점 미만 | `--color-match-weak` (회색) | 낮음 (Weak Match) |

---

### JobCard (채용 공고 카드)

검색 결과 목록 등에서 채용 공고의 핵심 요약 정보를 시각화하는 카드 아이템입니다.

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

### CursorList (무한 스크롤 목록 래퍼)

커서 기반 페이지네이션 목록을 감싸서 무중단 무한 스크롤을 구동하는 공통 컨테이너입니다.

```tsx
<CursorList
  query={jobsQuery}
  renderItem={(job) => <JobCard {...job} />}
  emptyMessage="검색 결과가 없습니다."
/>
```

내부적으로 `useInfiniteQuery` 캐시 상태와 `IntersectionObserver` 이벤트를 감지해 브라우저 뷰포트 하단 도달 시 자동으로 다음 페이지 목록 API를 호출합니다.

---

### ScoreBreakdownChart (세부 점수 레이더 차트)

공고 매칭 상세 페이지에서 5개 적합도 가중치 스코어를 정오각형 레이더 그래프로 그려내는 시각화 컴포넌트입니다.

```tsx
<ScoreBreakdownChart breakdown={{
  skillScore: 42,
  evidenceScore: 18.5,
  roleScore: 10,
  preferenceScore: 9,
  freshnessScore: 7.9
}} />
```

- 연동 라이브러리: Recharts (`RadarChart` 및 `Radar` 컴포넌트)

---

### ResumeUploader (드래그앤드롭 이력서 업로더)

마우스 드래그앤드롭 및 파일 선택창을 통합 제공하는 파일 업로드 컨트롤러입니다.

- 파일 용량 상한선 10MB 제약 준수, PDF 포맷 확장자만 선별 허용.
- 파일 업로드 전송 진행률(Progress Bar) 피드백 제공.
- 유효성 위반 또는 전송 실패 시 에러 알림 토스트 노출.

---

[◀ 이전 (디자인 시스템 토큰 명세)](tokens.ko.md) | [메인 인덱스](../../README.ko.md) | [다음 (결정 로그 인덱스) ▶](../../decision-log/README.ko.md)
