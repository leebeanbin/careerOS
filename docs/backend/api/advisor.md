# Advisor API Reference

Base URL: `/api/v1/advisor`

---

## Report

| Method | Endpoint | Status | Auth | Description |
|--------|----------|--------|------|-------------|
| POST | `/report` | 202 | USER | AI 커리어 분석 리포트 생성 트리거. Body: `{reason?: string}`. 분산락(5s)으로 중복 요청 방지. |
| GET | `/report/latest` | 200 | USER | 가장 최근 리포트 조회 |
| GET | `/report/history` | 200 | USER | 리포트 히스토리 목록 (최신순) |

### TriggerResponse

```json
{
  "reportId": "report-uuid",
  "status": "QUEUED",
  "estimatedSeconds": 30
}
```

### ReportResponse

```json
{
  "reportId": "report-uuid",
  "status": "COMPLETED",
  "summary": "Python 백엔드 포지션 적합도가 높습니다.",
  "strengths": ["FastAPI 프로젝트 경험", "PostgreSQL 최적화 이력"],
  "gaps": ["클라우드 인프라 경험 부족 (AWS/GCP)"],
  "recommendations": [
    { "type": "SKILL", "content": "AWS Solutions Architect 학습 권장" },
    { "type": "JOB", "jobId": "job-xxx", "content": "Backend Engineer @ Acme (매칭 87%)" }
  ],
  "generatedAt": "2026-06-25T12:00:00Z",
  "generatedBy": "BEANLLM_V2"
}
```

### Report status lifecycle

```
QUEUED → GENERATING → COMPLETED
                   ↘ FAILED
```

---

## 설계 노트

- 리포트는 AI 호출 비용이 크므로 **동일 사용자 중복 요청을 분산락으로 차단**
- 백그라운드 Worker가 Redis 큐에서 소비 후 AI API 호출
- 완료 시 `AdvisorReportCompletedEvent` 발행 → Notification 도메인이 푸시 전송

---

> Full flow: [wiki/backend/advisor.md](../../../wiki/backend/advisor.md)
