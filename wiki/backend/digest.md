# Digest Domain

## 도메인 책임

신규 채용 공고를 모든 활성 후보자에 대해 스코어링하고, AI 서사(narrative)를 붙여 dinobot 웹훅으로 일별 발송.  
중복 방지(`JobDigestRecord`)와 AI 비용 격리(카드당 1 AI call, 실패 시 원본 반환)가 핵심.

---

## API 표면

HTTP 엔드포인트 없음. `DailyDigestScheduler`가 트리거하고 `HarnessEngine`이 실행한다.

---

## 실행 파이프라인

```
DailyDigestScheduler (cron 0 0 8 * * *, @ConditionalOnProperty app.digest.scheduler.enabled=true)
  └── DailyDigestAgentImpl.runDailyDigest()
        └── HarnessEngine.execute(AgentIntent.DAILY_DIGEST, null)

DAILY_DIGEST 워크플로 스텝 순서:
  1. FetchNewJobsStep           — FindJobsSince24hTool → ctx["newJobs"]
  2. ScoreJobsForAllUsersStep   — 후보자 × 공고 스코어 → ctx["scoresByUser"]
  3. DeduplicateDigestStep      — 오늘 이미 발송한 공고 제거 → ctx["dedupedScores"]
  4. FormatDigestStep           — JobCardDto 생성 (matchedSkills, missingSkills) → ctx["digestPayload"]
  5. AiEnrichDigestStep         — 카드별 AI narrative 생성 → ctx["digestPayload"] (갱신)
  6. PostToWebhookStep          — NotificationChannelRouter.send() + JobDigestRecord 저장
```

### 스텝별 핵심 동작

| 스텝 | 입력 컨텍스트 키 | 출력 컨텍스트 키 | 비고 |
|------|----------------|----------------|------|
| FetchNewJobsStep | — | `newJobs` | FindJobsSince24hTool 위임 |
| ScoreJobsForAllUsersStep | `newJobs` | `scoresByUser` | TOP_N=5 per user |
| DeduplicateDigestStep | `scoresByUser` | `dedupedScores` | `findSentJobIds(allJobIds, today)` 단일 배치 쿼리 ✅ |
| FormatDigestStep | `dedupedScores` | `digestPayload` | `findByUserId(userId)` per user ⚠️ N+1 |
| AiEnrichDigestStep | `dedupedScores`, `digestPayload` | `digestPayload` | AI call per card, 실패 시 card 원본 반환 |
| PostToWebhookStep | `digestPayload` | — | send 후 JobDigestRecord 일괄 저장 |

---

## JobDigestRecord 중복 방지

```
collection: job_digest_records
compound unique index: {jobId: 1, digestDate: 1}

DeduplicateDigestStep: 오늘 이미 발송된 jobId 필터링
PostToWebhookStep: 발송 완료 카드마다 JobDigestRecord.of(jobId, today) 저장
```

동일 날짜 동일 공고는 사용자별로 중복 발송되지 않는다.

---

## AI Narrative 생성 (`AiEnrichDigestStep`)

```
GenerateNarrativeTool.invoke(Input(candidateSummary, jobDescription))
  → aiClient.call(model, SYSTEM_PROMPT, content, "NARRATIVE")
  → on AiCallException: return FALLBACK = "This role matches your technical skills and experience profile."

AiEnrichDigestStep.enrichCard(card, scoredJob, candidateSummary):
  → try GenerateNarrativeTool.invoke(...)
  → on any Exception: log.warn + return original card (narrative=null)
```

- 모델: `harnessProperties.modelFor("generate-narrative")` (설정 키 `app.harness.model-map.generate-narrative`)
- 후보자 summary 최대 10개 스킬 사용
- 그래프 없는 경우: summary = "Experienced software engineer"

---

## 운영 주의사항

### A. 동시성 / 분산 환경

| 시나리오 | 위험도 | 현황 | 대응 |
|----------|--------|------|------|
| 스케줄러 중첩 실행 | 낮음 | `cron` 고정 시각 — cron은 동일 시각 중복 실행 없음 ✅ | |
| DailyDigestScheduler 다중 인스턴스 | 중간 | `@ConditionalOnProperty` 비활성 기본 ✅, 활성화 시 다중 Pod 동시 실행 가능 | 활성화 인스턴스를 1개로 제한하거나 Redis 분산 락 추가 |

### B. DB / 쿼리 성능

| 쿼리 | 인덱스 | 비고 |
|------|--------|------|
| `findSentJobIds(allJobIds, today)` | `{jobId, digestDate}` unique index ✅ | DeduplicateDigestStep — 단일 배치 쿼리 ✅ (N+1 해소) |
| `findByUserId` (CandidateGraph) | `userId unique index` ✅ | ScoreJobsForAllUsersStep + FormatDigestStep 각각 1 쿼리 per user ⚠️ 이중 N+1 |
| `findByUserId` (CandidatePreference) | userId index ✅ | ScoreJobsForAllUsersStep — per user |
| `findAllReadyUserIds` | status index 필요 ⚠️ | 전체 활성 후보자 ID 로드 |

**이중 N+1**: `ScoreJobsForAllUsersStep`과 `FormatDigestStep`이 동일 userId에 대해 `findByUserId(CandidateGraph)`를 각각 호출. AgentContext를 통해 그래프 맵을 공유하면 해결 가능.

### C. AI 비용 폭발 위험

| 시나리오 | 비용 |
|----------|------|
| 후보자 1,000명 × TOP_N 5개 | 5,000 AI call/일 |
| 후보자 10,000명 × TOP_N 5개 | 50,000 AI call/일 |

- AI call 실패 시 카드 원본 반환 → 비용은 0이지만 사용자는 서사 없는 카드 수신
- **rate limit 위험**: AiEnrichDigestStep이 순차적으로 AI 호출 → GPT rate limit(TPM/RPM) 초과 가능
- 대응 방안: `app.digest.ai-enrich.enabled=false` 기능 플래그, 또는 배치 AI 호출

### D. 웹훅 실패 격리

- `PostToWebhookStep`에서 `channelRouter.send(payload)` 실패 시 예외 전파 → `DailyDigestScheduler`의 catch 블록에서 로그 후 종료
- `JobDigestRecord` 저장은 send 성공 후 → 웹훅 실패 시 다음 날 동일 공고가 재발송될 수 있음 (중복 발송)
- 대응: send + record 저장을 원자적으로 처리하거나, JobDigestRecord를 send 전에 저장 후 send 실패 시 롤백

### E. 메모리 / 스레드

- `ScoreJobsForAllUsersStep`: `findAllReadyUserIds()` → 전체 후보자 ID 메모리 로드. 후보자 수 증가 시 OOM.
- `newJobs` 리스트 무제한: 24시간 내 신규 공고가 대량인 경우 `O(users × jobs)` 스코어 계산 → CPU 폭증

### F. 보안 / 데이터 무결성

| 항목 | 상태 |
|------|------|
| 웹훅 시크릿 검증 | `X-Webhook-Secret` 헤더 — `app.dinobot.webhook-secret` 설정 필요 ✅ |
| 발송 대상 분리 | 후보자별 `UserDigestSection` — userId 기반 라우팅 ✅ |
| 공고 설명 AI 전달 크기 제한 | `job.getDescription()` 전체 전달 ⚠️ — 대형 JD는 토큰 비용 + 타임아웃 위험 |

---

## 테스트 커버리지 매트릭스

| 테스트 클래스 | 유형 | 커버 시나리오 |
|--------------|------|--------------|
| `DailyDigestSchedulerTest` | Unit | runDailyDigest agent 위임, agent 예외 미전파 |
| `ScoreJobsForAllUsersStepTest` | Unit | 공고 없음 빈 맵, 사용자 없음 빈 맵, TOP_N 5개 제한, 점수 내림차순 정렬 |
| `DeduplicateDigestStepTest` | Unit | 이미 발송된 공고 필터링, 전부 중복 시 사용자 제외 |
| `FormatDigestStepTest` | Unit | 빈 dedupedScores 빈 payload, 그래프 없음 전체 missingSkills, 그래프 있음 matched/missing 분류 |
| `AiEnrichDigestStepTest` | Unit | 정상 enrichment, narrative 생성 실패 폴백, 그래프 없음 fallback summary, 빈 payload, null payload |
| `PostToWebhookStepTest` | Unit | 빈/null payload skip, 성공 시 record 저장, 웹훅 실패 시 record 미저장 |
| `DailyDigestWebhookIntegrationTest` | Integration (WireMock) | NotificationChannelRouter → dinobot 웹훅 전송, 빈 payload도 POST |

### 커버리지 갭

| 누락 시나리오 | 우선순위 |
|--------------|---------|


---

## 알려진 제약 및 TODO

| # | 제약 | 영향 | 권장 조치 |
|---|------|------|-----------|
| 1 | ScoreJobsForAllUsersStep + FormatDigestStep 이중 N+1 (CandidateGraph) | 사용자 수 비례 DB 쿼리 | ctx에 `graphMap(userId → CandidateGraph)` 공유 |
| 2 | AI call per card → 대규모 사용자 시 비용 폭발 | GPT 비용 + rate limit | 기능 플래그 + 배치/비동기 AI 호출 |
| 4 | 웹훅 실패 시 JobDigestRecord 미저장 → 다음 날 중복 발송 가능 | 사용자 중복 수신 | send 전 record 저장 + 실패 시 보상 처리 |
| 5 | `findAllReadyUserIds()` 전체 로드 | 후보자 증가 시 OOM | 커서 기반 배치 처리 |
| 6 | 다중 Pod 환경에서 스케줄러 중복 실행 | 중복 digest 발송 | Redis 분산 락 또는 단일 인스턴스 제한 |
