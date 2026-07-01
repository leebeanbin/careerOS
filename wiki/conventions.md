# CareerOS Project Conventions & Standards (Index)

Welcome to the CareerOS central rules and conventions index. This folder houses guidelines that both developers and AI agents must follow to ensure code quality, consistency, and proper context management.

---

## 📚 Conventions Index

* **[Coding Style & Backend Patterns](./rules/coding-style.md)**
  - Class designs (Controller, Service, Repository ports/adapters)
  - Event-driven state updates & transaction rules
  - Distributed locks and `@CurrentUser` argument resolver
  - AOP structured logging & performance logging guidelines
  - Backend slice and integration testing conventions

* **[Documentation Rules (3-Tier Structure)](./rules/documentation.md)**
  - Roles of `README.md` (3-minute landing page for humans)
  - Technical manuals structure under `docs/`
  - AI and developer conventions under `wiki/`

* **[LLM Integration Guidelines](./rules/llm-guidelines.md)**
  - Provider configurations & structured output requirements
  - Schema validations and numeric type coercion
  - Resiliency fallback rules

* **[Git & Commit Guidelines](./rules/git-convention.md)**
  - Conventional commits specification
  - Code attribution and branch guidelines

* **[Project Package Layout](./rules/package-structure.md)**
  - Domain package standards and global module directory structures

* **[Pull Request Review Checklist](./rules/review-checklist.md)**
  - Self-audit checklist to verify design constraints and rules before code commit

* **[Project Inspection Checklist](./rules/inspection-process.md)**
  - Checklist for auditing quality, security, and schema consistency across domains.
