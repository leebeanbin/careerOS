# Backend Documentation Index

🌐 **English** | [한국어](./README.ko.md)

This directory contains specifications, diagrams, and decisions relating directly to the Spring Boot backend application.

---

## 🗺️ Architecture Specs

* [System Overview](architecture/system-overview.md) — Domain packages layout, layered port-adapter pattern, event-driven async flow, and full class diagrams. Contains the canonical system architecture, event flow, and queue/worker Mermaid diagrams.

CareerOS is a **Modular Monolith** where 14 domain packages communicate exclusively via `ApplicationEvent`. All expensive async work (AI analysis, GitHub sync, match scoring, advisor reports) runs in `@Scheduled` Redis queue workers — keeping HTTP response times under 200ms regardless of AI call latency.

**Match Score Breakdown** — Weights and formulas for candidate-to-job fitness calculation.

![Match Score Breakdown](../assets/match-score-breakdown.png)

---

## 🔗 Complete API References

Concise endpoint references by domain. Full flow documentation lives in [wiki/backend/](../../wiki/backend/).

* [Auth & User API](api/auth.md) — Signup, login, JWT token rotation (Access/Refresh), and user profile management.
* [Resume API](api/resume.md) — PDF upload, OCR text parsing, and AI-driven skill extraction.
* [Candidate API](api/candidate.md) — Candidate Graph retrieval and country/role/remote job preferences.
* [GitHub API](api/github.md) — OAuth & public ID sync, repository heuristic analysis, and skill evidence logging.
* [Job API](api/job.md) — Job search (keyword + semantic), saved jobs, apply-click logs, and admin CRUD.
* [Matching API](api/match.md) — Match score calculation and AI narrative explanations.
* [Advisor API](api/advisor.md) — AI advisor report generation and dashboard cache retrieval.
* [Notification API](api/notification.md) — In-app notification lists and read/unread lifecycle.
* [Taxonomy API](api/taxonomy.md) — Core skill and role dictionaries with alias mappings.
* [Audit API](api/audit.md) — AI token usage budgets and API request metrics logs.

---

## 💾 Database & Security

* [ERD Specification](database/erd.md) — Entity definitions, MongoDB models, index optimizations, and relational mappings.
* ![ERD Diagram](../assets/erd-visual.png)
* [Security Configuration](security/security-config.md) — IP allowlists, CORS setups, JWT filter, and AES-256 token encryption.

---

[◀ Previous (Security Configuration)](security/security-config.md) | [Main Index](../README.md) | [Next (Auth API Reference) ▶](api/auth.md)
