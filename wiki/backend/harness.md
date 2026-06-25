# AI Harness Engine

## 개요

`global/ai/harness/` 패키지는 CareerOS의 멀티스텝 AI 워크플로우 조율 레이어다.
기존 `AiStructuredExtractorImpl` 하나에 뭉쳐 있던 재시도·평가·로깅 로직을 분리하고,
새 에이전트를 추가할 때 스텝만 만들면 되는 구조를 제공한다.

---

## 아키텍처

```
HarnessEngine.execute(intent, userId)
  ├── AgentContextBuilder  ← 인텐트별 필요 도메인 데이터 프리로드
  ├── AgentPlanner         ← 인텐트 → List<AgentStep> 결정
  └── AgentWorkflowEngine  ← 스텝 순차 실행
        └── per step:
              ├── AgentRetryManager  ← AiFallbackPolicy 위임
              └── HarnessLogger      ← AuditService + MDC runId
```

### 핵심 타입

| 타입 | 역할 |
|---|---|
| `AgentIntent` | 워크플로우 종류 (DAILY_DIGEST, RESUME_MATCHING, ONBOARDING) |
| `AgentContext` | 불변 데이터 컨테이너. `with(key, value)` → 새 인스턴스 |
| `AgentStep` | 단위 작업 인터페이스 |
| `AgentPlan` | intent + List<AgentStep> |
| `AgentMemory` | 런타임 중간 결과 저장 (runId 스코프, finally에서 clear) |
| `AgentTool` | 도메인 서비스를 이름 기반으로 래핑 |
| `AgentToolRegistry` | name → AgentTool 맵 |

---

## 컴포넌트 교체 가능성

모든 Harness 컴포넌트는 인터페이스다. `@Primary` + `@ConditionalOnProperty`로 교체.

| 컴포넌트 | 인터페이스 | 교체 방법 |
|---|---|---|
| AI 모델 | `AiClient` | `app.ai.provider: claude` |
| 스텝별 모델 | `app.harness.models.*` | yml 값 변경만 |
| 플래너 | `AgentPlanner` | `app.harness.planner: llm` |
| 평가기 | `AgentEvaluator` | `app.harness.evaluator: confidence` |
| 재시도 | `AgentRetryManager` | `app.harness.retry: circuit-breaker` |
| 툴 | `AgentTool` | 같은 `name()`으로 새 빈 |
| 알림 채널 | `NotificationChannel` | 새 `@Component` 추가 |

---

## 에이전트 목록

### DailyDigestAgent

`domain/digest/` — 매일 08:00 KST 실행 (`DIGEST_SCHEDULER_ENABLED=true`로 활성화)

스텝 순서:
1. `FetchNewJobsStep` — 최근 24h 신규 공고 조회
2. `ScoreJobsForAllUsersStep` — 전체 READY 사용자 × 공고 점수 계산 (유저당 top 5)
3. `DeduplicateDigestStep` — `job_digest_records`로 중복 제거
4. `FormatDigestStep` — `DinoJobDigestPayload` 조립 (matchedSkills/missingSkills 분류)
5. `AiEnrichDigestStep` — 카드별 AI 내러티브 생성 (`GenerateNarrativeTool`, 실패 시 원본 반환)
6. `PostToWebhookStep` — `NotificationChannelRouter` 경유 Discord/Telegram 전송

### ResumeMatchingAgent

`domain/agent/` — API 트리거 또는 그래프 업데이트 후 호출

스텝 순서:
1. `LoadCandidateContextStep` — GraphStatus.READY 검증
2. `FindSimilarJobsStep` — 스킬 텍스트 임베딩 → 벡터 유사 공고
3. `BatchScoreJobsStep` — top 10 결정론적 점수화
4. `GenerateMatchNarrativeStep` — AI 내러티브 생성 (실패 시 폴백 텍스트)
5. `DiscordNotifyStep` — score ≥ 70 강매칭 시 `NotificationChannelRouter.sendMatchAlert()` 호출

### OnboardingAgent

`domain/onboarding/` — dinobot `/onboard` 커맨드로 시작

스텝 순서:
1. `ValidateCareerGoalStep` — 커리어 목표 입력값 검증
2. `ProcessResumeUploadStep` — 이력서 OCR → TokenBudgetManager(8000자) → 분석 트리거
3. `AnalyzePinnedReposStep` — HybridRepoSelectionStrategy → GitHub 분석 트리거
4. `BuildInitialGraphStep` — CandidateGraphBuilder.rebuild() → status READY 확인

---

## 토큰 최적화

### TokenBudgetManager

`global/ai/harness/token/`

- `applyBudget(text, stepName)` — HarnessProperties에서 stepName별 max chars 조회 후 잘라냄
- 설정: `app.harness.budget.resume-extraction: 8000`, `app.harness.budget.github-readme: 2000`

### SmartTruncationStrategy

앞 70% + 뒤 30% 보존, 중간에 `[...중략...]` 삽입

### ContextPruner

`global/ai/harness/context/`

- 스텝 완료 후 대용량 원본 키 제거
- `prune(ctx, "rawResumeText")` → 해당 키 없는 새 AgentContext 반환

---

## GitHub 레포 선택 전략

`domain/github/strategy/`

| 전략 | 설명 |
|---|---|
| `PinnedRepoStrategy` | GitHub GraphQL로 핀 레포 조회 |
| `HeuristicRepoStrategy` | README·size·language 점수 기반 자동 추천 |
| `UserDesignatedStrategy` | OnboardingSession.designatedRepos에서 로드 |
| `HybridRepoSelectionStrategy` | UserDesignated → Pinned → Heuristic, 최대 15개 |

---

## 멀티채널 알림

`global/outbound/`

- `NotificationChannel` 인터페이스
- `DiscordWebhookChannel` — dinobot POST `/careeros/jobs/daily`
- `TelegramNotificationChannel` — `TELEGRAM_ENABLED=true`일 때만 등록
- `NotificationChannelRouter` — 활성 채널 모두 호출, 개별 채널 실패 격리

### 발송 페이로드

| 페이로드 | 사용처 | 필드 |
|---------|--------|------|
| `DinoJobDigestPayload` | DailyDigestAgent → PostToWebhookStep | digestDate, sections[]{userId, topJobs[JobCardDto]} |
| `MatchAlertPayload` | ResumeMatchingAgent → DiscordNotifyStep | userId, jobId, title, companyName, score, matchedSkills, missingSkills, narrative, applyUrl |

`MatchAlertPayload.narrative` — AI 내러티브 생성 성공 시 포함, 실패 시 `null`.  
`JobCardDto.narrative` — AiEnrichDigestStep 성공 시 포함, 실패 시 `null`.

---

---

## 운영 주의사항

### A. AgentContext 메모리 성장

`AgentContext`는 `with(key, value)` 호출마다 새 인스턴스를 생성하는 불변 컨테이너.  
`ScoreJobsForAllUsersStep`에서 `Map<Long, List<ScoredJob>>`을 ctx에 저장 → 후보자/공고 수 비례 메모리 점유.

- `ContextPruner.prune(ctx, "rawResumeText")` — 대용량 원본 키 제거 가능
- DAILY_DIGEST 후보자 1,000명 × top 5 공고 → `scoresByUser` 맵이 수 MB 점유 가능

### B. TokenBudgetManager 적용 범위

현재 적용:
- `resume-extraction`: 8,000 chars (이력서 본문)
- `github-readme`: 2,000 chars (README)

미적용:
- `AiEnrichDigestStep`의 `jobDescription` — 대형 JD 전체 전달 가능 ⚠️ (토큰 비용 + 타임아웃 위험)
- 대응: `harnessProperties.budget("digest-job-description")` 추가 권장

### C. 스텝 실패 격리

`SequentialAgentWorkflowEngine`의 예외 처리 정책에 따라:
- 스텝 예외 → 하네스 전체 중단 or 다음 스텝 계속 진행 (설정에 따라 다름)
- `AiEnrichDigestStep`: 카드별 AI 실패 → try-catch 후 원본 카드 반환 ✅
- `DiscordNotifyStep`: `sendMatchAlert` 실패 시 예외 전파 가능 ⚠️ — 웹훅 장애가 ResumeMatching 워크플로 중단

### D. ResumeMatchingAgent Discord 알림 조건

`DiscordNotifyStep.STRONG_MATCH_THRESHOLD = 70.0`

- `scoredJobs.get(0).score() < 70` → 알림 없음
- `score >= 70` → `sendMatchAlert` → dinobot에 전송
- 후보자 관련 없는 알림 오발송 방지: ctx.userId()로 사용자 격리 ✅

### E. OnboardingAgent 상태 관리

`OnboardingSession` 엔티티에 현재 단계 저장.  
단계 실패 시 `OnboardingState.FAILED` → 다음 `/onboard` 커맨드로 재시작.

- `AnalyzePinnedReposStep` 실패 → 온보딩 중단 but CandidateGraph은 부분 구성 가능
- `BuildInitialGraphStep`에서 `GraphStatus.READY` 확인 — 실패 시 온보딩 FAILED

---

## 테스트 커버리지 매트릭스

| 테스트 클래스 | 유형 | 커버 시나리오 |
|--------------|------|--------------|
| `HarnessEngineImplTest` | Unit | execute 흐름, 스텝 순서 |
| `FallbackPolicyAgentRetryManagerTest` | Unit | 재시도 정책, 폴백 전환 |
| `BatchScoreJobsStepTest` | Unit | 점수 정렬, top-10, 선호도 없음 |
| `GenerateMatchNarrativeStepTest` | Unit | AI 내러티브 생성, 실패 폴백 |
| `DiscordNotifyStepTest` | Unit | 강매칭 알림, 임계값 미달 스킵, 빈 목록 스킵, 그래프 없음, 내러티브 포함 |
| `AiEnrichDigestStepTest` | Unit | narrative 생성, AI 실패 폴백, 그래프 없음, 빈 payload |
| `DeduplicateDigestStepTest` | Unit | 중복 제거, 전부 중복 시 사용자 제외 |
| `ScoreJobsForAllUsersStepTest` | Unit | 공고 없음 빈 맵 반환, 사용자 없음 빈 맵 반환, TOP_N 제한(5개), 점수 내림차순 정렬 |
| `FormatDigestStepTest` | Unit | 빈 dedupedScores 빈 payload 반환, 그래프 없음 전체 스킬 missingSkills, 그래프 있음 matchedSkills/missingSkills 분류 |
| `PostToWebhookStepTest` | Unit | 빈 payload skip, null payload skip, 성공 시 웹훅 전송+record 저장, 웹훅 실패 시 record 미저장 |
| `ProcessResumeUploadStepTest` | Unit | 이력서 업로드 처리 |
| `ValidateCareerGoalStepTest` | Unit | 유효 목표 context 저장, null 목표 DomainException, 공백 목표 DomainException |
| `BuildInitialGraphStepTest` | Unit | resumeId 있음 rebuild 트리거, resumeId 없음 rebuild 스킵 |
| `DailyDigestSchedulerTest` | Unit | runDailyDigest agent 위임, agent 예외 시 전파 안 함 |

### 커버리지 갭

| 누락 시나리오 | 우선순위 |
|--------------|---------|
| `AgentContext` 메모리 성장 (대규모 유저 시나리오) | 낮음 |

---

## 설정

```yaml
app:
  harness:
    models:
      generate-narrative: gpt-4o
      resume-extraction: gpt-4o-mini
    budget:
      resume-extraction: 8000
      github-readme: 2000
  dinobot:
    base-url: ${DINOBOT_BASE_URL:http://localhost:8001}
    webhook-secret: ${DINOBOT_WEBHOOK_SECRET:}
  telegram:
    enabled: ${TELEGRAM_ENABLED:false}
  digest:
    scheduler:
      enabled: ${DIGEST_SCHEDULER_ENABLED:false}
```
