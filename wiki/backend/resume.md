# Resume Domain

## 도메인 책임

이력서 업로드(PDF), 텍스트 추출, AI 구조화 분석, 사용자 검토·확정, 활성 이력서 관리, 레이아웃 리뷰.  
분석 완료(NEEDS_REVIEW) 후 사용자가 `PATCH /profile`로 확정하면 `ResumeAnalyzedEvent` → CandidateGraph 업데이트.

---

## API 표면

| Method | Endpoint | 응답코드 | 설명 |
|--------|----------|---------|------|
| POST | `/api/v1/resumes` | **201** | PDF 업로드. `multipart/form-data`, 필드명 `file`. 최대 10MB, PDF only |
| GET | `/api/v1/resumes` | 200 | 내 이력서 목록 (전체, 정렬: 최신순) |
| GET | `/api/v1/resumes/{resumeId}` | 200 | 이력서 상세 (소유권 검증) |
| GET | `/api/v1/resumes/{resumeId}/analysis` | 200 | AI 분석 결과. 미분석 시 빈 결과, NEEDS_REVIEW 시 draft 반환 |
| PATCH | `/api/v1/resumes/{resumeId}/profile` | 200 | 사용자 검토 확정. NEEDS_REVIEW 상태만 가능. 확정 후 ANALYZED 전환 |
| PATCH | `/api/v1/resumes/{resumeId}/active` | 200 | 활성 이력서 지정 (ANALYZED 상태만 가능) |
| DELETE | `/api/v1/resumes/{resumeId}` | **204** | 이력서 삭제. 활성 이력서는 삭제 불가 |
| GET | `/api/v1/resumes/{resumeId}/download` | 200 | PDF 원본 다운로드 (Content-Disposition: attachment) |
| GET | `/api/v1/resumes/{resumeId}/layout-review` | 200 | AI 레이아웃 리뷰 (강점/개선점/ATS호환성) |

---

## 핵심 플로우

### 업로드 → 분석 파이프라인

```
POST /api/v1/resumes
  → validateFile (null/empty/size/contentType 검증)
  → FileStorage.store(userId, "resumes", fileName, bytes, "application/pdf")
  → Resume.create(userId, fileName, storagePath, sizeBytes)  [status=UPLOADED, active=false]
  → resumeRepository.save()
  → publishEvent(ResumeUploadedEvent)  [traceId 포함]
  → 응답: 201 {resumeId, status=UPLOADED, analysisQueued=true}

ResumeEventListener.onResumeUploaded  (@TransactionalEventListener AFTER_COMMIT, @Async)
  → Redis LPUSH queue:resume-analysis {traceId, userId, resumeId}
  [실패 시: log.error, 메시지 유실 — DLQ 없음]

ResumeAnalysisWorker  (@Scheduled fixedDelay=1000ms)
  → Redis RPOP queue:resume-analysis
  → ResumeAnalysisService.analyze(userId, resumeId)
     @DistributedLock(key='lock:resume-analysis:{userId}:{resumeId}', leaseTime=30s)
     → resume.startAnalysis()  [status=ANALYZING]
     → FileStorage.retrieve(storagePath) → PdfTextExtractor
       [빈 텍스트면 OcrTextExtractor 폴백]
     → AiStructuredExtractor.analyzeResume(text)
         (basics + skills + workExperiences + educations + projects + warnings)
     → ResumeAnalysisValidator.validate(result)
         [basics null/name blank → RESUME_ANALYSIS_FAILED C008]
     → resume.markNeedsReview(result)  [status=NEEDS_REVIEW, draft 저장]
     ※ ResumeAnalyzedEvent는 이 시점에 발행하지 않음
  [예외 시: resume.markFailed() + publishEvent(ResumeAnalysisFailedEvent)]
  → redisQueueConsumer.ack(queueKey, raw)
```

### 사용자 확정(confirm) 플로우

```
PATCH /{resumeId}/profile  [RequestBody: ProfileUpdateRequest]
  → getByIdOrThrow + assertOwnership(userId)
  → resume.confirm(updated)  [NEEDS_REVIEW 아니면 DomainException C003 422]
      status: NEEDS_REVIEW → ANALYZED
  → resumeRepository.save()
  → publishEvent(ResumeAnalyzedEvent)  ← 이 시점에 발행
      → ResumeEventListener.onResumeAnalyzed (AFTER_COMMIT)
          → Redis 큐 → CandidateGraphBuilder.rebuild()
  → 응답: 200 AnalysisResponse {resumeId, status=ANALYZED, basics, skills, ...}
```

**ProfileUpdateRequest 구조:**
```json
{
  "basics": { "name": "홍길동", "email": "hong@example.com", "phone": "...", "summary": "...", "targetRole": "...", "links": [] },
  "workExperiences": [{ "companyName": "...", "title": "...", "startDate": "YYYY-MM", "endDate": "YYYY-MM", "description": "...", "skills": [] }],
  "educations": [{ "institution": "...", "degree": "...", "major": "...", "graduationDate": "YYYY-MM" }],
  "projects": [{ "name": "...", "description": "...", "skills": [] }]
}
```

### setActive 플로우

```
PATCH /{resumeId}/active
  → getByIdOrThrow + assertOwnership(userId)
  → resume.activate()  [ANALYZED 아니면 DomainException C003 422]
  → deactivateAllByUserIdExcept(userId, resumeId)  [나머지 전부 비활성화]
  → save
  → publishEvent(ResumeActivatedEvent)
  → 응답: 200 {resumeId, active=true}
```

### 삭제 플로우

```
DELETE /{resumeId}
  → getByIdOrThrow + assertOwnership(userId)
  → resume.isActive() == true → DomainException C003 422 [활성 이력서 삭제 불가]
  → resumeRepository.delete(resume)
  → 응답: 204 No Content
```

---

## 운영 주의사항

### A. 동시성 / 분산 환경

| 시나리오 | 위험도 | 현황 | 대응 |
|----------|--------|------|------|
| 동일 resumeId 동시 분석 | 낮음 | `@DistributedLock(leaseTime=30s)` 보호 ✅ | 30초 초과 분석 시 락 만료 후 중복 실행 가능 — 긴 분석 시 leaseTime 연장 고려 |
| 동시 setActive 요청 | 낮음 | `@DistributedLock(key='lock:resume-active:{userId}')` ✅ 적용 완료 | |

### B. DB / 쿼리 성능

| 쿼리 | 인덱스 | 비고 |
|------|--------|------|
| `findAllByUserId` | `resume.userId @Indexed` ✅ | 빠름 |
| `findActiveByUserId` | `{userId, active}` 복합 인덱스 ✅ | CompoundIndex 완료 |
| `deactivateAllByUserIdExcept` | `userId` 기반 업데이트 — 건수는 적음 | 현재 문제 없음 |

### C. 외부 의존성 장애 격리

| 의존성 | 장애 시 동작 | 격리 |
|--------|------------|------|
| FileStorage (로컬/S3) | 업로드 실패 → `FILE_STORAGE_FAILED` 500 | ✅ 서비스 레이어에서 잡힘 |
| AiStructuredExtractor (beanllm) | 분석 실패 → `resume.markFailed()` + 이벤트 발행 | ✅ try-catch 격리 |
| Redis 큐 | 이벤트 리스너 enqueue 실패 → log.error, 메시지 유실 | ⚠️ DLQ 없음 — 재큐잉 전략 필요 |
| OCR 폴백 | PDF 텍스트 추출 실패 시 OCR 시도 | ✅ 자동 폴백 |

### D. 큐 / 비동기 처리

- **fixedDelay=1000ms**: 처리 완료 후 1초 대기 → 분석 지연 시 큐 누적 가능. 소비자 추가 또는 fixedDelay 단축 고려.
- **DLQ 없음**: `nack` 시 메시지 재큐잉 (`RPUSH` to tail) — 영구 실패 시 무한 루프 가능. 재시도 카운터 또는 DLQ 패턴 필요.
- **@Async 리스너 예외**: `JsonProcessingException` 발생 시 로깅만, 이벤트 발행 트랜잭션은 이미 커밋됨 — 분석 큐잉 누락 감지 수단 없음.

### E. 메모리 / 스레드

- `fileStorage.retrieve()`: 전체 파일 바이트 메모리 로드. 10MB 제한 + 단건 처리이므로 현재 허용 범위.
- `findAllByUserId`: userId별 전체 로드 — 사용자당 최대 10개 제한 ✅. 업로드 시 count 체크 후 DomainException 반환.

### F. 보안 / 데이터 무결성

| 항목 | 상태 |
|------|------|
| 소유권 검증 | `resume.assertOwnership(userId)` — 모든 단건 접근 경로에서 검증 ✅ |
| 원본 텍스트 로깅 | 금지 (PII 포함 가능) — 현재 로깅 코드 없음 ✅ |
| 파일 유형 검증 | contentType 검사 (PDF only) + 크기 검사 (10MB) ✅ |
| 분석 중 상태 덮어쓰기 | `startAnalysis()` 먼저 저장 후 분석 — 분산 락으로 중복 방지 ✅ |
| confirm 소유권 검증 | `confirmProfile()` 내 `assertOwnership()` 호출 ✅ |
| 활성 이력서 보호 | 활성 이력서 삭제 시 C003 422 반환 ✅ |
| NEEDS_REVIEW에서 activate 방지 | `activate()` → `isAnalyzed()` 체크 — NEEDS_REVIEW는 통과 불가 ✅ |

---

## 테스트 커버리지 매트릭스

| 테스트 클래스 | 유형 | 커버 시나리오 |
|--------------|------|--------------|
| `ResumeControllerTest` | WebMvcTest | upload 201/400, list 200, getDetail 200/403, getAnalysis 200, confirmProfile 200/403/422, setActive 200/422, deleteResume 204/422, layoutReview 200/403/404 |
| `ResumeServiceTest` | Unit | uploadResume, setActive, confirmProfile 성공/소유권실패/상태불일치 |
| `ResumeAnalysisServiceTest` | Unit | analyze→NEEDS_REVIEW 확인, AI실패→FAILED, ResumeAnalyzedEvent 미발행 확인 |
| `ResumeAnalysisResultTest` | Unit | Basics record 생성, links null 기본값, WorkExperience.description, stub() basics 포함 |
| `ResumeTest` | Unit | markNeedsReview, confirm NEEDS_REVIEW→ANALYZED, confirm 잘못된 상태 C003, activate NEEDS_REVIEW 차단 |
| `ResumeExtractionSchemaTest` | Unit | SCHEMA basics 포함 검증, REQUIRED_KEYS "basics" 포함 |
| `ResumeAnalysisValidatorTest` | Unit | validateRawJson basics 누락 C008, validate basics null/name blank C008 |
| `ResumeLayoutReviewServiceTest` | Unit | review 성공, review 소유권 실패 |
| `OcrTextExtractorTest` | Unit | extract 정상, extract 빈결과 |
| `PdfTextExtractorTest` | Unit | extract 정상, extract 빈결과 |
| `ResumeEventListenerTest` | Unit | onResumeUploaded Redis 큐잉 성공, 직렬화 실패 시 예외 미전파 |

### 커버리지 갭

| 누락 시나리오 | 우선순위 |
|--------------|---------|
| ResumeAnalysisWorker (nack 경로, 메시지 파싱 실패) | 중 |
| Repository (MongoResumeRepository) 통합 테스트 | 중 |

---

## 알려진 제약 및 TODO

| # | 제약 | 영향 | 권장 조치 |
|---|------|------|-----------|
| 1 | DLQ 없음 — nack 시 무한 재시도 가능 | 영구 실패 메시지 큐 누적 | 재시도 카운터 헤더 + Dead Letter Queue 도입 |
| 2 | 분석 락 leaseTime=30s | 30초 초과 분석 시 중복 실행 | leaseTime을 AI 타임아웃(30s) + 여유(10s) 기준으로 설정 |
| 3 | OCR 텍스트 추출 실패 무처리 | 이미지 PDF 분석 불가 | OcrTextExtractor 실패 시 명시적 DomainException 발행 |
| 4 | NEEDS_REVIEW 영구 미확정 케이스 | 사용자가 `/profile` 미호출 시 CandidateGraph 미갱신 | 알림(Notification) 또는 TTL 기반 자동 확정 정책 검토 |
