# Backend Domain Overview

CareerOS 백엔드 도메인 문서 진입점.

---

## 시스템 아키텍처

![System Architecture](../../docs/backend/architecture/system-architecture.png)

---

## ERD

![ERD](../../docs/backend/database/erd-visual.png)

---

## 도메인 목록

| 도메인 | 설명 | 문서 |
|--------|------|------|
| Auth | 회원가입·로그인·토큰 갱신 | [auth.md](auth.md) |
| Resume | PDF 업로드·OCR·AI 분석 | [resume.md](resume.md) |
| Candidate | CandidateGraph, 스킬/경력 증거 모델 | [candidate.md](candidate.md) |
| GitHub | OAuth/사용자명 연동·레포 분석 | [github.md](github.md) |
| Job | 공고 정규화·검색·저장 | [job.md](job.md) |
| Collector | 외부 채용 소스 수집 파이프라인 | [collector.md](collector.md) |
| Sources | 수집 소스 정책·API 계약 | [sources.md](sources.md) |
| Matching | 적합도 점수 계산·설명 생성 | [matching.md](matching.md) |
| Advisor | AI 어드바이저 리포트·대시보드 | [advisor.md](advisor.md) |
| Taxonomy | 스킬·역할 표준 분류 데이터 | [taxonomy.md](taxonomy.md) |
| Notification | 인앱 알림 저장·조회 | [notification.md](notification.md) |
| Digest | 일별 채용 다이제스트 발송 | [digest.md](digest.md) |
| Audit | 도메인 이벤트 감사 로그 | [audit.md](audit.md) |
| AI | AI 프로바이더·프롬프트·폴백 규칙 | [ai.md](ai.md) |
| Harness | 멀티스텝 AI 워크플로우 엔진 | [harness.md](harness.md) |

---

## 이벤트 흐름

![Async Event Flow](../../docs/backend/architecture/event-flow.png)

## 큐 / Worker 아키텍처

![Queue + Worker Architecture](../../docs/backend/architecture/queue-architecture.png)

## 데이터 흐름 요약

```
Resume PDF → ResumeAnalysisWorker → CandidateGraph

GitHub → GithubSyncWorker → GithubRepositoryAnalysis → CandidateGraph

JobCollectionScheduler → Collectors → RawJob
  → JobNormalizationWorker → Job
  → MatchRecalculationWorker → Match → Advisor

DailyDigestScheduler (08:00 KST) → HarnessEngine → Discord/Telegram
```

## 영속성 분리

| 도메인 | 저장소 |
|--------|--------|
| User / Auth | PostgreSQL |
| Resume, Candidate, GitHub, Job, Match, Advisor, Audit, Notification | MongoDB |
| Cache / Queue / Lock | Redis |

전체 아키텍처 규칙은 [wiki/architecture.md](../architecture.md) 참조.
