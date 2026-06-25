# Candidate Domain

## 도메인 책임

사용자 커리어 프로파일의 통합 그래프(CandidateGraph) 관리.  
이력서 분석 결과 + GitHub 증거를 스킬/프로젝트/역할적합도로 통합. 매칭 스코어링의 입력 소스.

---

## API 표면

| Method | Endpoint | 응답코드 | 설명 |
|--------|----------|---------|------|
| GET | `/api/v1/candidates/me/graph` | 200 | 내 CandidateGraph (스킬, 버전, 역할 분류) |
| GET | `/api/v1/candidates/me/preferences` | 200 | 직무 선호도 조회 |
| PATCH | `/api/v1/candidates/me/preferences` | 200 | 선호도 업데이트 (국가/고용형태/리모트/역할) |

---

## CandidateGraph 구조

```
CandidateGraph {
  userId (unique index)
  version (단조 증가)
  status: EMPTY | READY
  skills: [{ skillName, confidence(0-1), strength(STRONG|MODERATE|WEAK), evidenceSet }]
  projects: [{ name, skills, description }]
  roleFits: [{ roleCategory, score }]
  primaryRoleCategory: String
  embedding: List<Double>  ← text-embedding-3-small 벡터
  updatedAt
}
```

---

## 핵심 플로우

### Graph Rebuild 트리거

```
1. ResumeAnalyzedEvent
     → CandidateEventListener (AFTER_COMMIT)
     → CandidateGraphBuilder.rebuild(userId, resumeId)

2. GithubSyncedEvent
     → CandidateEventListener (AFTER_COMMIT)
     → CandidateGraphBuilder.rebuild(userId, null)   ← 활성 이력서 자동 참조

3. updatePreferences()
     → CandidatePreference 저장
     → CandidateGraphBuilder.rebuild(userId, null) 동기 호출
     → CandidateGraphUpdatedEvent 발행

4. Taxonomy 버전 변경
     → 배치 작업으로 전체 rebuild 트리거 (별도 운영 절차)
```

### Graph rebuild 내부 흐름

```
CandidateGraphBuilder.rebuild(userId, resumeId)  [@Transactional(REQUIRES_NEW)]
  → Resume 로드 (resumeId 지정 or 활성 이력서)
  → SkillProfileBuilder.build(analysisResult)    → resumeSkills
  → GithubAnalysisRepository.findAllByUserId     → githubSkills
    per repo skill → SkillTaxonomy alias 매핑 → CandidateSkill(confidence=0.6, STRONG)
  → mergeSkills(resumeSkills, githubSkills)
    이력서 스킬 우선; GitHub는 putIfAbsent (대소문자 무관)
  → ProjectProfileBuilder.build(analysisResult)  → projects
  → RoleFitClassifier.classify(skills)           → roleFits
  → graphRepository.findByUserId or CandidateGraph.empty()
  → graph.applyAnalysis(skills, projects, roleFits, primaryRole)  [version++]
  → EmbeddingClient.embed("Role: X. Skills: ...")
    최대 30개 스킬 사용; 실패 시 warn 로그 + 임베딩 없이 저장
  → graphRepository.save()
  → publishEvent(CandidateGraphUpdatedEvent)

CandidateGraphUpdatedEvent (AFTER_COMMIT)
  → MatchEventListener: RedisMatchCacheRepository.invalidate + 재계산 큐잉
  → AdvisorCacheEventListener: RedisAdvisorCacheRepository.invalidate
```

### preferences update 플로우

```
PATCH /preferences
  → CandidatePreferenceRepository.save()
  → CandidateGraphBuilder.rebuild(userId, null)   ← 동기 호출, 느릴 수 있음
  → 응답: 200 PreferenceResponse
```

---

## 운영 주의사항

### A. 동시성 / 분산 환경

| 시나리오 | 위험도 | 현황 | 대응 |
|----------|--------|------|------|
| 이력서 분석 + GitHub sync 동시 완료 → 두 rebuild 동시 실행 | 낮음 | `@DistributedLock(key='lock:rebuild:{userId}', leaseTime=60s)` ✅ 적용 완료 | |
| preferences update 동기 rebuild + 이벤트 비동기 rebuild 중첩 | 낮음 | 같은 userId로 중첩 가능 — 버전 번호 증가로 추적 가능 | 동시성 낮음 수용 가능 |

### B. DB / 쿼리 성능

| 쿼리 | 인덱스 | 비고 |
|------|--------|------|
| `findByUserId` (CandidateGraph) | `userId @Indexed(unique=true)` ✅ | 빠름 |
| `findAllByUserId` (GithubRepositoryAnalysis) | userId 인덱스 ✅ | rebuild 시 전체 GitHub 분석 로드 |
| `findAll()` → aliasToId Map (SkillTaxonomy) | 전체 로드 후 메모리 필터 ✅ | rebuild() 최초 1회 로드 후 Map 조회 — N+1 제거 완료 |

### C. 외부 의존성 장애 격리

| 의존성 | 장애 시 동작 | 격리 |
|--------|------------|------|
| EmbeddingClient (OpenAI) | 임베딩 실패 → warn 로그 + 임베딩 없이 저장 | ✅ try-catch 격리 |
| GitHub Analysis Repository | 없음 → githubSkills = [] | ✅ 빈 리스트 반환 |
| ResumeRepository | 없음 → resumeSkills = [] | ✅ Optional 처리 |

### D. 큐 / 비동기 처리

- **이벤트 리스너 `@Async`**: `CandidateEventListener`의 rebuild 호출이 @Async라면 예외 소멸 주의.
- **preferences update 동기 rebuild**: API 응답 시간이 rebuild 완료에 의존 → AI embedding 호출 포함 시 응답 지연 가능.

### E. 메모리 / 스레드

- `buildGithubSkills`: `findAllByUserId` → LinkedHashMap 구성 — GitHub 레포 수 비례 메모리.
- `mergeSkills`: 이력서 + GitHub 스킬 합산 → List.copyOf 정적 리스트. unbounded 없음.

### F. 보안 / 데이터 무결성

| 항목 | 상태 |
|------|------|
| userId unique index | MongoDB unique index ✅ — 중복 그래프 방지 |
| 소유권 검증 | `graph.assertOwnership(userId)` 메서드 존재, 서비스 레이어에서 userId로 직접 조회 ✅ |
| 임베딩 필드 API 노출 | `GraphResponse`에 embedding 필드 없음 ✅ (벡터 미노출) |
| 분석 미완료 이력서 참조 | `analysisResult == null`이면 빈 스킬 목록 처리 ✅ |

---

## 테스트 커버리지 매트릭스

| 테스트 클래스 | 유형 | 커버 시나리오 |
|--------------|------|--------------|
| `CandidateControllerTest` | WebMvcTest | getGraph 200, getPreferences 200, updatePreferences 200 |
| `CandidateGraphTest` | Unit | empty 생성, applyAnalysis version++, updateEmbedding, hasEmbedding |
| `CandidateGraphBuilderTest` | Unit | rebuild 이력서 스킬, rebuild GitHub 스킬, 병합 우선순위, 임베딩 실패 폴백 |
| `SkillProfileBuilderTest` | Unit | extractedSkills → CandidateSkill 변환, 신뢰도 계산 |
| `CandidateServiceTest` | Unit | getGraph 조회, getGraph 없음 시 empty 반환, getPreferences 조회, getPreferences 없음 시 기본값, updatePreferences 기존 업데이트, updatePreferences 신규 생성 |
| `CandidateEventListenerTest` | Unit | onResumeAnalyzed rebuild 트리거, onResumeActivated rebuild 트리거, onGithubSynced resumeId=null rebuild 트리거 |

### 커버리지 갭

| 누락 시나리오 | 우선순위 |
|--------------|---------|
| SkillTaxonomy N+1 배치 조회 검증 | 중 |
| EmbeddingClient 호출 실패 시 그래프 저장 검증 | 중 |
| MongoDB Repository 통합 테스트 | 낮음 |

---

## 알려진 제약 및 TODO

| # | 제약 | 영향 | 권장 조치 |
|---|------|------|-----------|
| 1 | updatePreferences 동기 rebuild | 응답 지연 (embedding API 호출 포함) | 비동기 큐잉으로 전환 고려 |
| 2 | Taxonomy 버전 변경 시 전체 rebuild | 배치 운영 절차 없음 | 배치 작업 + 진행률 추적 구현 |
| 3 | 임베딩 30개 스킬 제한 | 스킬 > 30개인 후보자 임베딩 품질 저하 | 우선순위 높은 스킬 상위 선택 로직 개선 |
