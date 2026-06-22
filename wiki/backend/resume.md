# Resume Domain

## Purpose

Upload PDF resumes, extract text, run structured analysis, and feed Candidate Graph.

## Flow

```text
POST /api/v1/resumes
  -> Resume(status=UPLOADED)
  -> ResumeUploadedEvent
  -> ResumeAnalysisService
  -> Resume(status=ANALYZED or FAILED)
  -> ResumeAnalyzedEvent
  -> CandidateGraphUpdatedEvent
```

## Code Pattern

```text
ResumeController
ResumeService / ResumeServiceImpl
ResumeAnalysisService / ResumeAnalysisServiceImpl
ResumeRepository / MongoResumeRepository
ResumeDto
ResumeUploadedEvent
ResumeEventListener
```

## Worker Flow

```text
ResumeService.uploadResume
  -> FileStorage.store(userId, file)
  -> save Resume(status=UPLOADED)
  -> publish ResumeUploadedEvent

ResumeEventListener (AFTER_COMMIT)
  -> enqueue ResumeAnalysisMessage{traceId, userId, resumeId} to queue:resume-analysis

ResumeAnalysisWorker polls queue:resume-analysis (every 500ms)
  -> ResumeAnalysisService.analyze(userId, resumeId)
     @DistributedLock(key = 'lock:resume-analysis:' + userId + ':' + resumeId)
     -> extract text -> OCR fallback if needed
     -> AI extraction -> schema validation
     -> Resume(status=ANALYZED or FAILED)
     -> publish ResumeAnalyzedEvent or ResumeAnalysisFailedEvent
```

## Set Active Flow

```text
PATCH /api/v1/resumes/{resumeId}/active
  -> load Resume by resumeId, assert ownership (userId)
  -> assert Resume.status == ANALYZED (throws INVALID_RESUME_STATUS C003 if not)
  -> set isActive = true on this resume
  -> set isActive = false on all other resumes for userId (only one active at a time)
  -> save
  -> publish ResumeActivatedEvent(userId, resumeId)
```

Only resumes in `ANALYZED` status can be set active. Attempting to activate an `UPLOADED` or `FAILED` resume returns a domain error.

## ResumeAnalysisValidator

`ResumeAnalysisValidator` runs schema validation on the raw AI extraction result before the domain entity is updated.

It checks:
- Required fields are present (`skills`, `workExperiences`, `educations`).
- `skills` list is non-empty.
- Each `workExperience` has a non-blank `companyName` and `title`.
- Date ranges are internally consistent (startDate ≤ endDate).

On validation failure the exception propagates to `ResumeAnalysisServiceImpl.analyze`, which catches it, calls `resume.markFailed(...)`, and publishes `ResumeAnalysisFailedEvent`. The AI extraction result is never persisted in a partially-valid state.

## Rules

- PDF only in MVP.
- Max 10MB — enforced by Spring multipart config AND validated in service before storage.
- Failed analysis does not overwrite active Candidate Graph.
- Raw resume text must not be logged.
- Analysis result must be schema-validated before saving.
- File key format: `resumes/{userId}/{yyyyMMdd}-{uuid8}.pdf` (see spec 03 section 25).
