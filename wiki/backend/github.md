# GitHub Domain

## 도메인 책임

GitHub를 개발자 역량의 근거(Evidence)로 활용: OAuth/Public 연결, 레포지토리 분석(스킬 추출), CandidateGraph 업데이트.

---

## API 표면

| Method | Endpoint | 응답코드 | 설명 |
|--------|----------|---------|------|
| POST | `/api/v1/github/connect` | **201** | OAuth 또는 Public username으로 GitHub 연결. Body: `{mode, code?, username?}` |
| GET | `/api/v1/github/profile` | 200 | 연결된 GitHub 프로필 조회 |
| DELETE | `/api/v1/github/connect` | **204** | GitHub 연결 해제 (토큰 삭제, 분석 기록 유지) |
| POST | `/api/v1/github/sync` | **202** | 레포지토리 동기화 시작. Body(optional): `{force: bool}` |
| GET | `/api/v1/github/sync/{syncId}` | 200 | 동기화 진행 상태 폴링 |
| GET | `/api/v1/github/repositories` | 200 | 내 레포지토리 분석 목록 |
| PATCH | `/api/v1/github/repositories/{repositoryId}` | 200 | 레포지토리 포함/제외 설정. Body: `{included: bool}` |

---

## 핵심 플로우

### 연결 플로우

```
POST /connect (mode=oauth)
  → GithubClient.exchangeCodeForToken(code)         ← GitHub API 외부 호출
  → GithubClient.fetchUserProfile(token)            ← GitHub API 외부 호출
  → AesTokenEncryptor.encrypt(token)                ← AES-256-GCM 암호화
  → profileRepository.upsert(userId, login, encryptedToken)
  → publishEvent(GithubConnectedEvent)
    → GithubEventListener: audit + auto-queue sync

POST /connect (mode=public)
  → profileRepository.upsert(userId, username, token=null)
  → publishEvent(GithubConnectedEvent)
  → GithubEventListener: auto-queue sync           ← 연결 시 즉시 sync 큐잉
```

### 동기화 → 분석 파이프라인

```
POST /sync → 202
  → GithubSyncStatus.queued(userId) 저장
  → Redis LPUSH queue:github-sync {userId, syncId, force}
  → publishEvent(GithubSyncStartedEvent)

GithubSyncWorker (@Scheduled fixedDelay=1000ms)
  → Redis RPOP queue:github-sync
  → GithubAnalysisService.runSync(userId, syncId, force)
     → syncStatus.start()
     → GithubProfile 로드, encryptedToken → AES decrypt
     → GithubClient.fetchRepositories(username, token)  ← GitHub API
     → existingByRepoId 맵으로 N+1 방지 (bulk load)
     → CompletableFuture.supplyAsync 병렬 레포 분석 (commonPool)
       per repo:
         RepositoryFilter.shouldInclude() → fork/극소/HTML-only 제외
         fetchRepositoryFiles(token, owner, name)
         SHA-256 contentHash 계산
         !force && 해시 동일 → markSkipped()
         else: analyzers 실행 → skills(distinct) → markAnalyzed(skills, contentHash)
     → syncStatus.complete()  → profile.markSynced()
     → publishEvent(GithubSyncedEvent)
       → CandidateGraphBuilder.rebuild(userId)  [resume + github 스킬 병합]
```

### Analyzer 구성

| 클래스 | 분석 대상 파일 | 추출 스킬 |
|--------|--------------|----------|
| `DependencyAnalyzer` | build.gradle, pom.xml, package.json, requirements.txt | Spring Boot, JPA, Redis, React, Python 등 |
| `DockerAnalyzer` | Dockerfile, docker-compose.yml | Docker, Docker Compose |
| `WorkflowAnalyzer` | .github/workflows/*.yml | GitHub Actions, Kubernetes, AWS |
| `ReadmeAnalyzer` | README.md | Kubernetes, Terraform, Elasticsearch 등 (WEAK) |

### 연결 해제 플로우

```
DELETE /connect
  → profile.disconnect() [encryptedToken = null]
  → profileRepository.save()
  → publishEvent(GithubDisconnectedEvent)
  ※ GithubRepositoryAnalysis 기록 유지 (스킬 근거 보존)
  ※ CandidateGraph 자동 무효화 없음 — 재연결+재sync 시 갱신
```

---

## 운영 주의사항

### A. 동시성 / 분산 환경

| 시나리오 | 위험도 | 현황 | 대응 |
|----------|--------|------|------|
| 동시 connect 요청 | 낮음 | upsert 패턴 (findByUserId + save) — MongoDB atomic upsert 아님 | 중복 프로필 생성 가능성 낮음 (userId 기준), unique index 권장 |
| 동시 sync 시작 | 중간 | 동시에 두 sync 메시지 큐잉 가능 → 두 syncStatus 문서 생성 후 병렬 실행 | 진행중 sync 존재 시 새 sync 거부 로직 없음 — `QUEUED/IN_PROGRESS` sync 존재 확인 필요 |
| 병렬 레포 분석 (CompletableFuture commonPool) | 중간 | commonPool 스레드 경합 — GitHub API rate limit 충돌 위험 | bounded executor 또는 레포당 delay 고려; public 모드 60req/hr 제한 주의 |

### B. DB / 쿼리 성능

| 쿼리 | 인덱스 | 비고 |
|------|--------|------|
| `findByUserId` (GithubProfile) | MongoDB 기본 `_id` — userId 별도 index 없음 ⚠️ | `{userId: 1}` unique index 추가 권장 |
| `findAllByUserId` (GithubRepositoryAnalysis) | userId @Indexed 여부 확인 필요 | 레포 수 증가 시 슬로우 쿼리 가능 |
| bulk load (existingByRepoId) | 단건 N+1 → Map 선로드로 해결 ✅ | 레포 수 > 100개 시 메모리 고려 |

### C. 외부 의존성 장애 격리

| 의존성 | 장애 시 동작 | 현황 |
|--------|------------|------|
| GitHub API (exchangeCodeForToken) | connect 실패 → 500 | ⚠️ 타임아웃/retry 없음, Circuit Breaker 없음 |
| GitHub API (fetchRepositories) | sync 실패 → syncStatus.fail() + 이벤트 | ✅ try-catch 격리 |
| Redis 큐 | enqueue 실패 시 log.error, sync 유실 | ⚠️ DLQ 없음 |

### D. 큐 / 비동기 처리

- **연결 시 자동 sync**: `GithubEventListener.onGithubConnected()` → 즉시 큐잉. 연결과 동시에 API 호출 발생.
- **fixedDelay=1000ms**: 1회 sync 완료(수분) 후 1초 대기. 큐 누적 시 대기 시간 선형 증가.
- **DLQ 없음**: nack 시 재큐잉 무한 반복 가능. 영구 실패 레포는 `FAILED` 상태로 저장되나 큐 메시지는 계속 처리됨.
- **병렬 분석 + MongoDB 저장**: CompletableFuture.join() 동기 대기 후 카운터 증가. 각 `analysisRepository.save()` 개별 호출 → saveAll 배치 최적화 가능.

### E. 메모리 / 스레드

- `existingByRepoId` Map: userId별 전체 레포 메모리 로드. 레포 수 급증 시 heap 주의.
- `CompletableFuture` commonPool: CPU bound 작업(파일 분석)에 적합하나, GitHub API 호출(I/O bound) 섞여 있어 스레드 점유 주의.

### F. 보안 / 데이터 무결성

| 항목 | 상태 |
|------|------|
| OAuth 토큰 암호화 | AES-256-GCM (AesTokenEncryptor). `encryptedToken` 필드 — 로그 노출 없음 ✅ |
| Public 모드 rate limit | 미인증 GitHub API 60req/hr. 레포 수 > 60이면 sync 실패 가능 ⚠️ |
| syncId 소유권 검증 | `getSyncStatus` — syncStatusRepository만 조회, userId 소유권 미검증 ⚠️ |
| 레포지토리 파일 접근 | 비공개 레포 = OAuth 토큰 필요. 토큰 없으면 fetchRepositoryFiles 실패 |

---

## 테스트 커버리지 매트릭스

| 테스트 클래스 | 유형 | 커버 시나리오 |
|--------------|------|--------------|
| `GithubControllerTest` | WebMvcTest | connect oauth 201, connect public 201, connect invalid mode 400, disconnect 204, disconnect 미연결 404, startSync 202, getSyncStatus 200, listRepositories 200, updateRepository 200 |
| `GithubAnalysisServiceTest` | Unit | runSync 성공, 레포 스킵(hash 동일), 레포 제외(filter), 레포 실패(개별 fallback) |
| `GithubRestClientTest` | Unit | exchangeCodeForToken, fetchUserProfile, fetchRepositories, fetchRepositoryFiles |
| `DependencyAnalyzerTest` | Unit | build.gradle 패턴 감지, pom.xml, package.json, requirements.txt |
| `DockerAnalyzerTest` | Unit | Dockerfile, docker-compose.yml |
| `HeuristicRepoStrategyTest` | Unit | 최근 커밋 필터, stargazer 가중치 |
| `HybridRepoSelectionStrategyTest` | Unit | pinned + heuristic 혼합 |
| `PinnedRepoStrategyTest` | Unit | pinned repo 우선 선택 |

### 커버리지 갭

| 누락 시나리오 | 우선순위 |
|--------------|---------|
| GithubSyncWorker (nack, 파싱 실패) | 중 |
| connectByOAuth 통합 (외부 API mock) | 중 |
| getSyncStatus 타 사용자 syncId 접근 (소유권 없음) | 높음 ⚠️ |
| GithubProfile Repository 단위 테스트 | 낮음 |

---

## 알려진 제약 및 TODO

| # | 제약 | 영향 | 권장 조치 |
|---|------|------|-----------|
| 1 | Public 모드 미인증 API 60req/hr | 레포 수 > 60 → sync rate limit 실패 | GithubRestClient에 rate limit 감지 + 지연 처리 |
| 2 | 동시 sync 진행 중 새 sync 허용 | 중복 작업, API 과부하 | startSync 시 `QUEUED/IN_PROGRESS` sync 존재 확인 → 거부 |
| 3 | getSyncStatus 소유권 미검증 | 타 사용자 syncId로 상태 조회 가능 | `syncStatus.assertOwnership(userId)` 추가 |
| 4 | GitHub API 타임아웃/Circuit Breaker 없음 | 느린 GitHub API → 동기화 스레드 블록 | RestClient timeout + Resilience4j Circuit Breaker |
| 5 | GithubProfile userId 인덱스 없음 | findByUserId 컬렉션 스캔 | `@Indexed` on userId 또는 unique compound index |
| 6 | nack 무한 재시도 | 영구 실패 메시지 큐 누적 | 재시도 카운터 헤더 + DLQ |
| 7 | disconnect 후 CandidateGraph 미갱신 | 탈퇴한 GitHub 스킬이 매칭에 계속 영향 | GithubDisconnectedEvent → CandidateGraph 재계산 고려 |
