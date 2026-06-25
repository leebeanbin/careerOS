# CareerOS 에코시스템 아키텍처

3개 프로젝트가 하나의 커리어 AI 플랫폼을 구성합니다.

| 프로젝트 | 역할 | 언어 / 프레임워크 | 테스트 |
|---------|------|-----------------|--------|
| **[beanllm](https://github.com/leebeanbin/beanllm)** | AI 인프라 — 8개 LLM 프로바이더 통합 라이브러리 (PyPI) | Python · Clean Architecture | 6,340 tests · 80% coverage |
| **[careerOS](https://github.com/leebeanbin/careerOS)** | 커리어 AI 플랫폼 백엔드 | Spring Boot 3.3 · 14 domains | 415 tests · 0 failures |
| **[dinobot](https://github.com/leebeanbin/dinobot)** | Discord 커리어 봇 — 온보딩 · 일일 공고 알림 | Python · FastAPI · Discord.py | — |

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
| careerOS → beanllm | `POST {BEANLLM_URL}/ai/complete` | LLM 텍스트 생성 (이력서 분석, 공고 정규화, 어드바이저, 내러티브) |
| careerOS → beanllm | `POST {BEANLLM_URL}/ai/embed` | 텍스트 임베딩 생성 (1536차원, Atlas Vector Search용) |

**요청/응답:**
```json
// POST /ai/complete
Request:  { "model": "gpt-4o-mini", "system": "...", "content": "...", "image_base64": null }
Response: { "content": "...", "tokens_used": 412 }

// POST /ai/embed
Request:  { "text": "Java Spring Boot developer with 3 years..." }
Response: { "embedding": [0.012, -0.034, ...], "dimensions": 1536 }
```

**유스케이스별 모델:**
| 유스케이스 | 모델 | 이유 |
|-----------|------|------|
| 이력서 추출 | gpt-4o-mini | 고빈도, 구조화 추출 — 비용 최적화 |
| 공고 정규화 | gpt-4o-mini | 배치 처리, 저비용 |
| 어드바이저 리포트 | gpt-4o | 고품질 분석 필요 |
| 매칭 내러티브 | gpt-4o | 자연스러운 설명 생성 |
| 임베딩 | text-embedding-3-small | 1536차원, 비용/성능 균형 |

**테스트 격리:**
```yaml
app.ai.provider: mock   # BeanllmAiClient 대신 StubAiStructuredExtractor 사용
                        # AI 호출 없이 415개 테스트 전부 실행
```

---

### careerOS → dinobot

| 방향 | 엔드포인트 | 인증 | 트리거 |
|------|-----------|------|--------|
| careerOS → dinobot | `POST /careeros/jobs/daily` | `X-Webhook-Secret` | 매일 08:00 UTC `DailyDigestAgent` |

**페이로드 (JobCard):**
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

**dinobot Discord 출력:**
```
🔍 오늘의 채용 공고 — 2026-06-25   총 5개 선별

[91점] Backend Engineer @ Kakao
  ✅ 매칭 스킬: Java, Spring Boot, Redis
  ❌ 부족 스킬: Kafka
  Backend · KR · HYBRID
```

---

### dinobot → careerOS (역방향)

디노봇 온보딩 과정에서 사용자 입력을 careerOS REST API로 전달합니다.

| 단계 | dinobot 동작 | careerOS API |
|------|------------|-------------|
| CAREER_GOAL | 커리어 목표 수집 | `PATCH /api/v1/candidates/me/preferences` |
| RESUME | PDF 첨부파일 다운로드 후 전달 | `POST /api/v1/resumes` (multipart) |
| GITHUB | GitHub 사용자명 수집 | `POST /api/v1/github/connect` |
| COMPLETE | CandidateGraph 상태 조회 | `GET /api/v1/candidates/me/graph` |

---

## 로컬 전체 스택 실행

```bash
# 1. beanllm 프록시 서버 실행 (포트 8002)
cd beanllm
pip install beanllm[all]
python -m beanllm.server  # 또는 docker compose up

# 2. careerOS 실행 (포트 8080)
cd careerOS
docker compose up -d  # PostgreSQL, MongoDB, Redis
./gradlew bootRun --args='--spring.profiles.active=local'
# application-local.yml: app.ai.beanllm-url=http://localhost:8002

# 3. dinobot 실행 (포트 8001 / 8888)
cd dinobot
poetry install
CAREEROS_API_URL=http://localhost:8080 poetry run python run.py
```

**환경 변수 연결:**
```
careerOS:
  BEANLLM_URL=http://localhost:8002          → beanllm
  DINOBOT_BASE_URL=http://localhost:8001     → dinobot
  DINOBOT_WEBHOOK_SECRET=<공유 비밀값>

dinobot:
  CAREEROS_API_URL=http://localhost:8080     → careerOS
  CAREEROS_WEBHOOK_SECRET=<공유 비밀값>     → careerOS와 동일값
```

---

## 기술 결정 요약

| 결정 | 선택 | 근거 |
|------|------|------|
| AI 호출 방식 | beanllm 프록시 경유 | API 키 중앙화, 모델 교체 격리, 테스트 mock 지원 |
| 알림 전달 방식 | careerOS → dinobot 웹훅 | 느슨한 결합, 채널 추가/제거 careerOS 코드 변경 불필요 |
| 온보딩 진입점 | Discord → dinobot → careerOS | 비개발자 친화적 UX, 복잡한 멀티스텝 대화를 dinobot 상태 머신이 처리 |
| 언어 혼합 | Java(careerOS) + Python(beanllm, dinobot) | 각 언어의 강점 사용 — Spring Boot의 엔터프라이즈 안정성 + Python의 AI 생태계 |
