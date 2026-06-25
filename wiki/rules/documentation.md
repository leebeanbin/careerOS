# Documentation Structure (3-Tier Structure)

We follow a structured 3-tier documentation model to balance readability, technical depth, and LLM context engineering:

```text
Repository
│
├── README.md              # Landing Page (3-minute summary for human readers)
│
├── docs/                  # Detailed technical specifications for human developers and interviewers
│   ├── backend/           # Backend-specific specs
│   │   ├── architecture/
│   │   ├── api/
│   │   ├── database/
│   │   └── security/
│   │
│   ├── frontend/          # Frontend-specific specs (e.g. Next.js)
│   │   ├── architecture/
│   │   └── design-system/
│   │
│   ├── infra/             # Infrastructure & operations
│   │   ├── deployment/
│   │   └── monitoring/
│   │
│   ├── playbooks/         # Runbooks & incident response manuals
│   ├── performance/       # Load tests & performance metrics
│   ├── testing/           # QA & Test plans
│   ├── adr/               # Architecture Decision Records
│   ├── decision-log/      # Minor tech decisions log (e.g. Redis TTL adjustments)
│   ├── assets/            # Static diagrams and image assets (draw.io, erd, etc.)
│   └── _templates/        # Blueprints for AI/dev consistent output
│
└── wiki/                  # Coding conventions, prompts, and guidelines for AI and developers
    ├── conventions.md      # TOC Index
    ├── rules/             # General coding rules & checklists
    │   ├── coding-style.md
    │   ├── documentation.md
    │   ├── git-convention.md
    │   ├── package-structure.md
    │   └── review-checklist.md
    └── agents/            # (Optional) Specific AI prompt guides (claude.md, gemini.md)
```

---

## 1. README.md (Landing Page)
- **Goal:** Get the reader to understand the project in 3 to 5 minutes.
- **Audience:** Human developers, hiring managers, general audience.
- **Structure:**
  - **Overview / Intro:** Short 1-2 sentence pitch, hero graphic.
  - **Features:** Bullet points of the primary user-facing capabilities.
  - **Architecture:** High-level system diagram.
  - **Tech Stack:** Simple summary table of core technologies.
  - **Documentation Links:** Index linking to specific technical docs in `docs/`.
  - **Quick Start:** Quickest possible way to get up and running.
  - **Performance / Highlights:** Brief showcase of key achievements.
- **Reference Template:** `docs/_templates/README-template.md`

---

## 2. docs/ (Human Technical Manuals)
- **Goal:** Detailed architectural, design, and API manuals that developers and technical interviewers read.
- **Audience:** Technical humans (visitors, interviewers, developers).
- **Subfolders:**
  - `backend/`, `frontend/`, `infra/` — Domain/stack-specific architectures and designs.
  - `playbooks/` — Step-by-step resolution manuals for server/database incidents or deployments.
  - `adr/` — Architecture Decision Records (high-level structural choices, e.g., Choice of Database).
  - `decision-log/` — Running log of minor decisions (e.g., key TTLs, config parameters changes).
  - `assets/` — Raw diagram files (draw.io, erd) referenced inside documentation.
  - `_templates/` — Blueprints for documents.

---

## 3. wiki/ (AI & Developer Coding Rules)
- **Goal:** Coding rules, prompts, checklists, and conventions for developers and AI agents.
- **Audience:** Coding agents (LLMs) and developers working on code logic.
- **Content:**
  - `conventions.md` — Central Index of all rules.
  - `rules/` — Modular, lightweight markdown rules.
  - `agents/` — Custom setup instructions tailored to specific LLM agents (e.g., Claude, Cursor, Gemini) if necessary.

