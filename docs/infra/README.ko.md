# 인프라 및 배포 명세서 인덱스

🌐 [English](./README.md) | **한국어**

이 디렉토리는 시스템 아키텍처 배포 토폴로지, 지속적 통합(CI/CD) 워크플로우 및 통합 모니터링/로그 필드 표준 명세서를 보관합니다.

---

## ☁️ [배포 아키텍처 명세 (Deployment Topology)](deployment/docker-compose.ko.md)
- [로컬 Docker 환경 설정 (Docker Blueprints)](deployment/docker-compose.ko.md) — 로컬 개발용 DB(PostgreSQL, MongoDB) 및 캐시(Redis) 구성.
- [운영 AWS ECS 환경 설정 (Production AWS Setup)](deployment/aws-ecs.ko.md) — Fargate 태스크 정의서, SSM 파라미터 제어 및 오토스케일링.
- [MongoDB Atlas 벡터 인덱스 설정 (Atlas Search Setup)](deployment/atlas-vector-search-setup.ko.md) — 시맨틱 유사 공고 검색용 클라우드 아틀라스 벡터 인덱스 명세.

## 📊 [모니터링 및 로깅 명세 (Monitoring & Logging)](monitoring/logging-fields.ko.md)
- [로그 구조화 표준 필드 (Structured Log Fields)](monitoring/logging-fields.ko.md) — Logback 공통 JSON 스키마 필드 및 비동기 MDC 추적 전파.
- [Prometheus 및 Grafana 수집 지표 (Prometheus & Grafana)](monitoring/grafana.ko.md) — 백엔드 Actuator 메트릭 수집 및 핵심 대시보드 PromQL 정의.

---

[◀ 이전 (아키텍처 의사결정 이력)](../adr/ADR-007-deterministic-match-scoring.ko.md) | [메인 인덱스](../README.ko.md) | [다음 (운영 AWS ECS 배포) ▶](deployment/aws-ecs.ko.md)
