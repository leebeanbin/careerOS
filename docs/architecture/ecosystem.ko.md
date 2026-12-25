# CareerOS 에코시스템 아키텍처

🌐 [English](./ecosystem.md) | **한국어**

3개 독립된 프로젝트가 결합되어 하나의 커리어 AI 플랫폼을 구성합니다:

| 프로젝트 | 역할 | 언어 / 프레임워크 | 테스트 |
|---------|------|-----------------|--------|
| **[beanllm](https://github.com/leebeanbin/beanllm)** | AI 인프라 — 8개 LLM 프로바이더 통합 라이브러리 (PyPI 배포) | Python · Clean Architecture | [6,454개 통과 · 124개 스킵 · 커버리지 80%](https://github.com/leebeanbin/beanllm/actions/runs/51633314760/job/159597736436) |
| **[careerOS](https://github.com/leebeanbin/careerOS)** | 커리어 AI 플랫폼 백엔드 허브 | Spring Boot 3.3 · 14개 도메인 | `@Test` 543개 · [CI 536개 통과](https://github.com/leebeanbin/careerOS/actions/runs/51710601007) |
| **[dinobot](https://github.com/leebeanbin/dinobot)** | Discord 커리어 봇 — 온보딩 및 일일 공고 배포기 | Python · FastAPI · Discord.py | — |

---

## 시스템 연결 다이어그램

```mermaid
graph TB
    subgraph beanllm ["🧠 beanllm (Python · PyPI)"]
        BL["Unified LLM Client\n8 providers\nClean Architecture"]
    end

    subgraph careeros ["🚀 careerOS (Spring Boot 3.3)"]
        direction TB
        AIC["AiClient / EmbeddingClient\n인터페이스"]
        BC["BeanllmAiClient\nBeanllmEmbeddingClient"]
        DOM["14개 도메인\nresume · job · match\nadvisor · candidate · …"]
        NCR["NotificationChannelRouter\nDiscordWebhookChannel"]
        AIC --> BC
        DOM --> AIC
        DOM --> NCR
    end

    subgraph dinobot ["🤖 dinobot (Python · FastAPI · Discord.py)"]
        WH["POST /careeros/jobs/daily\n(X-Webhook-Secret 검증)"]
        EMB["Discord Embed 빌더\ncareeros_embed.py"]
        DC["Discord 채널\n일일 다이제스트"]
        OB["온보딩 대화 상태 머신\nCAREER_GOAL → RESUME\n→ GITHUB → COMPLETE"]
        WH --> EMB --> DC
    end

    BC -->|"POST /ai/complete\nmodel, system, content"| BL
    BC -->|"POST /ai/embed\ntext → List[Double] 1536d"| BL
    NCR -->|"POST /careeros/jobs/daily\n매일 08:00 UTC"| WH
    OB -->|"이력서 PDF 업로드\nGitHub 연동 요청"| DOM
```

---

## 연결 인터페이스 명세

### careerOS → beanllm

| 방향 | 엔드포인트 | 설명 |
|------|-----------|------|
| careerOS → beanllm | `POST {BEANLLM_URL}/ai/complete` | 텍스트 생성 (이력서 파싱, 공고 정규화, 어드바이저 리포트, 점수 설명) |
| careerOS → beanllm | `POST {BEANLLM_URL}/ai/embed` | 텍스트 임베딩 벡터 생성 (1536차원, Atlas Search 연동용) |

**요청/응답 규격:**
```json
// POST /ai/complete
Request:  { "model": "gpt-4o-mini", "system": "...", "content": "...", "image_base64": null }
Response: { "content": "...", "tokens_used": 412 }

// POST /ai/embed
Request:  { "text": "Java Spring Boot developer with 3 years..." }
Response: { "embedding": [0.012, -0.034, ...], "dimensions": 1536 }
```

**AI 모델 라우팅 정책:**
| 유스케이스 | 사용 모델 | 모델 선정 근거 |
|-----------|------|------|
| 이력서 파싱 | gpt-4o-mini | 고빈도, 구조화된 스키마 추출 목적 — 비용 효율성 극대화 |
| 공고 정규화 | gpt-4o-mini | 배치 처리 및 빠른 처리 속도 |
| 어드바이저 리포트 | gpt-4o | 깊이 있는 종합 분석 품질 필요 |
| 매칭 점수 설명 | gpt-4o | 자연스러운 문장 생성 능력 |
| 텍스트 임베딩 | text-embedding-3-small | 표준 임베딩 벡터 아웃풋 생성 |

**테스트 격리 정책:**
```yaml
app.ai.provider: mock   # BeanllmAiClient 대신 가상 Stub 응답 사용
```

기본 CI는 외부 AI API를 호출하지 않으며 `live` 태그가 붙은 테스트 7개를 제외합니다.

---

### careerOS → dinobot

| 방향 | 엔드포인트 | 인증 방식 | 트리거 시점 |
|------|-----------|------|--------|
| careerOS → dinobot | `POST /careeros/jobs/daily` | `X-Webhook-Secret` | 매일 08:00 UTC `DailyDigestAgent` 스케줄링 실행 시 |

**페이로드 규격 예시 (JobCard):**
```json
{
  "sections": [
    {
      "userId": 1,
      "discordChannelId": "1234567890",
      "jobs": [
        {
          "jobId": "...",
          "title": "Backend Engineer",
          "company": "Kakao",
          "score": 91,
          "matchedSkills": ["Java", "Spring Boot", "Redis"],
          "missingSkills": ["Kafka"],
          "workType": "HYBRID",
          "country": "KR",
          "roleCategory": "BACKEND"
        }
      ]
    }
  ]
}
```

---

### dinobot → careerOS (역방향 연동)

온보딩 단계의 대화 상태 및 업로드 파일을 careerOS REST API로 전달합니다.

| 온보딩 단계 | dinobot 동작 | careerOS 대상 API 엔드포인트 |
|------|------------|-------------|
| CAREER_GOAL | 사용자가 입력한 커리어 목표 수집 | `PATCH /api/v1/candidates/me/preferences` |
| RESUME | 대화창에 첨부된 이력서 PDF 파일 다운로드 및 전달 | `POST /api/v1/resumes` (multipart/form-data) |
| GITHUB | 사용자의 GitHub ID 수집 | `POST /api/v1/github/connect` |
| COMPLETE | 생성 완료된 후보자 프로필 그래프 조회 | `GET /api/v1/candidates/me/graph` |

---

## 기술 결정 요약 (Technical Decisions)

| 주요 결정 사항 | 선택 방안 | 결정 사유 |
|------|------|------|
| AI 연동 구조 | beanllm 프록시 경유 | API 키의 중앙 관리, 백엔드 모델 변경 격리, 테스트 모의 데이터 용이성 |
| 알림 전송 구조 | Webhook 기반 Push | 느슨한 결합 지향; 알림 채널 추가/수정 시 백엔드 재컴파일 불필요 |
| 온보딩 채널 | 대화형 UI (Discord) | 직관적인 UX 구현; 복잡한 멀티스텝의 대화 흐름을 파이썬 봇 엔진이 중재 |
| 다중 언어 구성 | Java(백엔드) + Python(에이전트/봇) | Spring Boot의 타입 안정성 및 보안성 + Python의 AI 생태계 시너지 활용 |

---

[◀ 이전 (문서 인덱스)](../README.ko.md) | [다음 (백엔드 명세서 인덱스) ▶](../backend/README.ko.md)
