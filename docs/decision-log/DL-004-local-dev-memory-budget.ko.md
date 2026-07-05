# DL-004: 로컬 개발 메모리 예산 (Ollama 동시성 + Docker Desktop VM)

🌐 [English](./DL-004-local-dev-memory-budget.md) | **한국어**

* **날짜:** 2026-07
* **상태:** 확정

---

## 결정

16GB 로컬 개발 머신에서, 자동 감지 기본값 대신 두 리소스 설정을 명시적으로 제한한다:

- **Ollama**: `OLLAMA_NUM_PARALLEL=1`, `OLLAMA_MAX_LOADED_MODELS=2`, `OLLAMA_MAX_QUEUE=128` (실제 사용 패턴과 일치 — 채팅 모델 1개 + 임베딩 모델 1개, 둘 다 `keep_alive=-1`로 상주. 이 하드웨어엔 어차피 실질적인 병렬 추론 여력이 없음).
- **Docker Desktop VM 메모리**: 자동 기본값(호스트 RAM의 약 50%)에서 ~3GB로 축소 — Docker Desktop Settings → Resources UI에서 수동 설정 (이 Docker Desktop 버전에서는 안전한 파일 기반 오버라이드를 찾지 못함 — 배경 참고).

이건 **인프라/운영 설정 결정이지 애플리케이션 코드가 아니다.** careerOS 자체에 메모리 압박 감지나 백프레셔 로직을 추가하지 않았다.

---

## 배경

한 세션 안에서 Ollama 러너 프로세스가 두 번 "멈춘 것처럼" 보였다 — `/api/tags`(모델과 무관한, 지극히 가벼운 엔드포인트)가 60초 넘게 완전히 무응답이었는데, 러너 프로세스의 CPU 사용률은 거의 0%였다. 낮은 CPU + 완전 무응답은 진짜 연산 정지가 아니라 스왑에서 페이지를 읽어오길 기다리며 블록된 프로세스의 전형적인 신호다.

실측으로 확인됨: `sysctl vm.swapusage`가 16GB 머신에서 **스왑 14.3GB 중 12.6GB 사용 중**을 보여줬다. 근본 원인: `docker system info`로 확인한 결과 Docker Desktop의 Linux VM 하나가 **7.65GB**를 할당받고 있었고, Ollama에 상주한 모델 2개(qwen3:8b + qwen3-embedding:0.6b)가 추가로 ~6GB를 더해 — **16GB 머신에서 macOS 자체, JVM, Gradle 데몬, Next.js dev 서버가 뭘 쓰기도 전에 이미 13.65GB가 소진**된 상태였다.

이건 이 프로젝트의 이전 결정과도 이어진다: 로컬 임베딩 모델 크기(qwen3-embedding:0.6b vs 8b)를 16GB 제약을 고려해서 골랐지만, 그 사이징은 beanllm을 도커화하기 *이전*에 한 것이었다 — 당시엔 Docker Desktop VM 자체의 오버헤드가 메모리 예산에 안 들어가 있었고, 나중에 beanllm을 도커로 옮기면서 두 번째 큰 소비자가 된 것이다.

---

## 왜 애플리케이션 레벨 로직이 아닌가

검토했으나 기각: careerOS JVM 내부에서 OS 레벨 스왑 압박을 감지해서 AI 호출을 조절하는 방안.

- 압박의 원인이 **완전히 별개의 OS 프로세스**(Docker의 VM, Ollama의 모델 러너)에서 온다 — JVM은 호스트 레벨 스왑 사용량을 신뢰성 있게, 이식 가능하게 관찰할 방법이 없고, macOS 전용으로 뭔가 만들어봐야 다른 환경에선 안 통한다.
- careerOS 자체의 요청 동시성은 이미 원인에서 배제됐다: `AsyncConfig.eventExecutor`와 모든 `@Scheduled` 워커(`JobNormalizationWorker`, `MatchRecalculationWorker` 등)는 Spring 기본 단일 스레드 태스크 스케줄러 위에서 돈다 — careerOS가 AI 호출을 동시에 여러 개 쏘는 코드 경로 자체가 없다. 병목은 순전히 독립적으로 실행되는 프로세스들 사이의 OS 레벨 메모리 경합이었다.
- 정확한 기존 레버는 Ollama 자체의 admission-control 설정(`OLLAMA_NUM_PARALLEL` / `OLLAMA_MAX_QUEUE` / `OLLAMA_MAX_LOADED_MODELS`)과 Docker Desktop의 리소스 제한 — 둘 다 정확히 이 목적을 위해 이미 만들어져 있다. 이미 있고 더 잘 검증된 메커니즘을 그대로 흉내 내는 부서지기 쉬운 플랫폼 종속 코드를 새로 짜는 건 잘못된 고도다.

---

## 적용 범위

- `ollama serve`는 `OLLAMA_NUM_PARALLEL=1 OLLAMA_MAX_LOADED_MODELS=2 OLLAMA_MAX_QUEUE=128` 환경변수와 함께 시작해야 함 (현재 `brew services`로 관리되지 않고 세션마다 수동 시작 — 영구 launchd 오버라이드는 설정 안 함).
- Docker Desktop 메모리 제한: Settings → Resources → Memory에서 수동 설정(~3GB). 설치된 Docker Desktop 버전에서는 안전한 파일 기반 오버라이드를 못 찾음 — `settings-store.json`을 포함해 `~/Library/Group Containers/group.com.docker/`와 `~/Library/Application Support/Docker Desktop/` 아래 모든 파일을 뒤졌으나 `memoryMiB` 형태의 키가 어디에도 없었음.

---

[◀ 이전](DL-003-branch-scoped-few-shot-memory.ko.md) | [메인 인덱스](../../README.ko.md) | 다음 ▶ 없음
