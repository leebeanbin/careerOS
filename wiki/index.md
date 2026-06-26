# CareerOS Wiki

CareerOS is an AI Career Advisor for developers.

This wiki is the project knowledge base for both developers and AI agents. It follows a Karpathy-style context engineering approach: important project behavior, domain rules, AI usage, prompts, and implementation conventions are written down in files that can be loaded before work starts.

## System Overview

```text
Resume PDF
  -> Resume Analysis
  -> Candidate Graph

GitHub
  -> Repository Analysis
  -> Evidence
  -> Candidate Graph

Job Sources
  -> Collectors
  -> Raw Jobs
  -> Normalized Jobs
  -> Search + Matching

Candidate Graph + Jobs
  -> Match Engine
  -> Advisor Dashboard
  -> Apply Link
```

## Core Wiki Pages

- [architecture.md](architecture.md) — system architecture and openFinance-aligned structure
- [conventions.md](conventions.md) — coding, testing, and commit conventions
- [extending.md](extending.md) — new domain and feature checklist
- [agent-tasks.md](agent-tasks.md) — task-to-context routing table

## Backend Domain Pages

- [backend/README.md](backend/README.md) — domain overview, system architecture diagram, ERD
- [backend/ai.md](backend/ai.md) — AI provider, prompt, validation, fallback rules
- [backend/harness.md](backend/harness.md) — multi-step AI workflow engine (HarnessEngine, agents, steps)
- [backend/resume.md](backend/resume.md) — resume upload and analysis
- [backend/candidate.md](backend/candidate.md) — Candidate Graph and evidence model
- [backend/github.md](backend/github.md) — GitHub sync and repository analysis
- [backend/job.md](backend/job.md) — raw and normalized job model
- [backend/collector.md](backend/collector.md) — job collector strategy pattern
- [backend/sources.md](backend/sources.md) — source API/web collection policy
- [backend/matching.md](backend/matching.md) — match scoring and explanation
- [backend/advisor.md](backend/advisor.md) — advisor dashboard and reports
- [backend/taxonomy.md](backend/taxonomy.md) — skill and role taxonomy, seed data
- [backend/notification.md](backend/notification.md) — in-app career event notifications
- [backend/digest.md](backend/digest.md) — daily job digest pipeline and webhook delivery
- [backend/audit.md](backend/audit.md) — domain event audit log

## Diagrams & Specs

- [docs/backend/README.md](../docs/backend/README.md) — backend docs index (architecture, API, DB, security)
- [docs/backend/architecture/system-overview.md](../docs/backend/architecture/system-overview.md) — full system spec with flows
- [docs/backend/database/erd.md](../docs/backend/database/erd.md) — complete ERD with all 22 entities
