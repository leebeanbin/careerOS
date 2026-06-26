# CareerOS 기술 문서 인덱스

🌐 [English](./README.md) | **한국어**

CareerOS 기술 문서 보관소에 오신 것을 환영합니다. 이 디렉토리는 시스템 아키텍처 사양서, 데이터베이스 스키마 정의서, 운영 매뉴얼 등 개발자 및 면접관을 위한 상세 명세서들을 포함하고 있습니다.

---

## 📂 문서 디렉토리 맵

### 💻 [백엔드 명세서 (Backend Specs)](backend/README.ko.md)
백엔드 아키텍처, API 엔드포인트 명세, 데이터베이스 구조 및 보안 설정에 대한 상세 문서입니다.
* [아키텍처 개요 (Architecture Overview)](backend/architecture/system-overview.ko.md) — 전체 클래스 구조, 모듈 목록 및 어플리케이션 레이아웃 규칙.
* [API 레퍼런스 (API Reference)](backend/api/auth.ko.md) — 10개 도메인에 대한 REST 페이로드 및 라우트 파라미터 규격.
* [데이터베이스 설계 (Database Design)](backend/database/erd.ko.md) — ERD 상세 명세, 스키마 구성, 인덱스 정책 및 영속성 분리 규칙.
* [보안 정책 (Security Policies)](backend/security/security-config.ko.md) — JWT 토큰 로테이션, 권한 검증 및 보안 필터 설정.

### 🎨 [프론트엔드 명세서 (Frontend Specs)](frontend/README.ko.md)
클라이언트 사이드 애플리케이션 흐름, 스타일링 및 디자인 시스템에 대한 상세 문서입니다.
* [클라이언트 아키텍처 (Client Architecture)](frontend/architecture/routing.ko.md) — 폴더 구조, 페이지 라우팅 및 네비게이션 구조.
* [상태 관리 (State Management)](frontend/architecture/state.ko.md) — 전역 상태 관리 전략, API 통신 캐시 정책.
* [디자인 시스템 명세 (Design System Specs)](frontend/design-system/tokens.ko.md) — 타이포그래피, 컬러 토큰 및 공통 UI 컴포넌트 규격.

### ☁️ [인프라 및 운영 (Infrastructure & Operations)](infra/README.ko.md)
클라우드 토폴로지, 환경 설정 구성 및 배포 전략 문서입니다.
* [배포 전략 (Deployment Strategy)](infra/deployment/docker-compose.ko.md) — 로컬 개발용 Docker Compose 구성 및 운영 환경용 AWS ECS 배포 명세.
* [모니터링 및 메트릭 (Monitoring & Metrics)](infra/monitoring/logging-fields.ko.md) — 로그 포맷 규격, Prometheus 수집 메트릭 및 Grafana 경보 규칙.

---

## 📝 설계 로그 및 가이드라인

* **[아키텍처 의사결정 이력 (ADR)](adr/ADR-001-postgresql-mongodb-hybrid.ko.md)**
  - 주요 아키텍처 의사결정 내역 (예: PostgreSQL/MongoDB 혼용, 분산 락 설계, AI 프로바이더 추상화).
* **[의사결정 로그 (Decision Log)](decision-log/README.ko.md)**
  - 세부적인 설정 및 구성 변경 이력 (예: JWT TTL 조정, 특정 컬렉션 인덱스 추가 내역).
* **[장애 대응 플레이북 (Runbooks)](playbooks/high-error-rate.ko.md)**
  - 시스템 및 데이터베이스 장애 상황 발생 시 단계별 복구 대응 가이드라인.

---

[메인 인덱스](../README.ko.md) | [다음 (에코시스템 아키텍처) ▶](architecture/ecosystem.ko.md)
