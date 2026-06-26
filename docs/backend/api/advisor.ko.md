# 어드바이저 API 명세서

🌐 [English](./advisor.md) | **한국어**

기본 URL: `/api/v1/advisor`

---

## 리포트 관리 (Report)

| HTTP 메서드 | 엔드포인트 | 상태코드 | 인증 필요 | 설명 |
|--------|----------|--------|------|-------------|
| POST | `/report` | 202 | USER | AI 종합 커리어 진단 보고서 생성 비동기 트리거. Body: `{reason?: string}`. 분산 락(5초)을 활용해 동일 사용자 중복 요청 차단. |
| GET | `/report/latest` | 200 | USER | 가장 최근에 성공한 종합 보고서 조회 |
| GET | `/report/history` | 200 | USER | 생성된 전체 보고서 히스토리 목록 조회 (최신 순) |

### 생성 트리거 응답 예시 (TriggerResponse)

```json
{
  "reportId": "report-uuid",
  "status": "QUEUED",
  "estimatedSeconds": 30
}
```

### 보고서 조회 상세 예시 (ReportResponse)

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

### 보고서 생성 상태 라이프사이클 (Report Status Lifecycle)

```
QUEUED (대기) → GENERATING (분석 중) → COMPLETED (분석 완료)
                                   ↘ FAILED (분석 실패)
```

---

## 아키텍처 설계 참고사항

- 커리어 분석 보고서는 다량의 AI 호출 토큰을 소비하고 추론 시간이 길기 때문에, **짧은 분산 락(5초) 정책을 적용하여 동일 유저의 중복 연타 호출을 시스템 진입점에서 차단**합니다.
- 백그라운드 Worker 스레드가 Redis 비동기 큐에서 메시지를 RPOP으로 읽어 순차적으로 AI API를 안전하게 실행합니다.
- 최종 보고서 작성이 완료되면 백엔드 도메인은 `AdvisorReportCompletedEvent`를 발행하고, 알림(Notification) 모듈이 이를 수신하여 인앱 알림 및 외부 채널 웹훅 알림을 자동 전송합니다.

---

[◀ 이전 (적합도 매칭 API 레퍼런스)](match.ko.md) | [다음 (알림 API 레퍼런스) ▶](notification.ko.md)
