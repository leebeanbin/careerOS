# CareerOS Technical Documentation Index

🌐 **English** | [한국어](./README.ko.md)

Welcome to the CareerOS technical documentation. This directory holds detailed system design specifications, database schemas, and operation manuals meant for developers, interviewers, and team members.

---

## 📂 Documentation Directory Map

### 💻 [Backend Specs](backend/README.md)
Detailed specs on backend architecture, API endpoints, database structures, and security configurations.
* [Architecture Overview](backend/architecture/system-overview.md) — Class structures, modules list, and application layout.
* [API Reference](backend/api/auth.md) — REST payloads & route parameters across 10 API domains.
* [Database Design](backend/database/erd.md) — ERD specifications, schemas, indexes, and persistence choices.
* [Security Policies](backend/security/security-config.md) — Authentication, JWT rotation, and role-based access control.

### 🎨 [Frontend Specs](frontend/README.md)
Detailed specs on client-side app flow, styling, and design system.
* [Client Architecture](frontend/architecture/routing.md) — Folder structure, page routing, and navigation logic.
* [State Management](frontend/architecture/state.md) — Global state, data fetching, and query caches.
* [Design System Specs](frontend/design-system/tokens.md) — Typography, color tokens, and UI component definitions.

### ☁️ [Infrastructure & Operations](infra/README.md)
Cloud topology, environment configurations, and deployment strategies.
* [Deployment Strategy](infra/deployment/docker-compose.md) — Docker Compose (local dev) and AWS ECS (production) configurations.
* [Monitoring & Metrics](infra/monitoring/logging-fields.md) — Logging specs, Prometheus metrics, and Grafana alert rules.

---

## 📝 Design Logs & Guidelines

* **[Architecture Decision Records (ADR)](adr/ADR-001-postgresql-mongodb-hybrid.md)**
  - Major technical choices (e.g. hybrid PostgreSQL/MongoDB storage, distributed locks, AI provider abstraction).
* **[Decision Log](decision-log/README.md)**
  - Continuous log of minor configuration parameters (e.g. changing JWT TTL, index changes).
* **[Runbooks & Incident Response Playbooks](playbooks/high-error-rate.md)**
  - Step-by-step resolution manuals for server/database incidents.

---

[Main Index](../README.md) | [Next (Ecosystem Architecture) ▶](architecture/ecosystem.md)
