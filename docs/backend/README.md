# Backend Documentation Index

This directory contains specifications, diagrams, and decisions relating directly to the Spring Boot backend application.

---

## Architecture

- [System Overview](architecture/system-overview.md) — domain layout, tech stack, port-adapter pattern
- [System Architecture Diagram](architecture/system-architecture.png)
- [Async Event Flow](architecture/event-flow.png) — full event chain: resume → analysis → graph → match → advisor
- [Queue + Worker Architecture](architecture/queue-architecture.png) — Redis LPUSH/RPOPLPUSH, 5 queues
- [Match Score Breakdown](architecture/match-score-breakdown.png)

## API Reference

Concise endpoint reference by domain. Full flow documentation lives in [wiki/backend/](../../wiki/backend/).

- [Auth & User API](api/auth.md) — signup, login, token rotation, profile, admin user management
- [Job API](api/job.md) — job search (keyword + semantic), saved jobs, admin CRUD

## Database

- [ERD Specification](database/erd.md) — entity definitions, relationships, indexes
- [ERD Diagram](database/erd-visual.png)

## Security

- [Security Configuration](security/security-config.md) — IP allowlist, CORS, JWT, AES-256-GCM token encryption
