# CareerOS Agent Rules

This repository uses a wiki-first workflow inspired by Andrej Karpathy-style context engineering: keep durable project knowledge in the repo so humans and AI agents can load the right context before changing code.

Before implementing a feature, read:

1. `wiki/index.md`
2. `wiki/agent-tasks.md`
3. The relevant domain wiki page under `wiki/backend/`
4. The relevant specification under `docs/specs/`

## Architectural Source of Truth

CareerOS follows the structure of `/Users/leebeanbin/Downloads/openFinance`:

```text
domain/{domain}/controller
domain/{domain}/service
domain/{domain}/repository
domain/{domain}/entity
domain/{domain}/dto
domain/{domain}/event
global/{common,exception,security,lock,config,aop,ai,storage}
```

Do not introduce a new architecture style unless the user explicitly asks for it.

## AI Usage Rule

AI behavior must be documented in wiki pages, not hidden only in code.

When editing prompts, provider routing, fallback logic, parsing, matching explanations, or advisor output:

- Read `wiki/backend/ai.md`.
- Update the relevant wiki page if behavior changes.
- Add or update tests.

## Code Rules

- Controllers depend on service interfaces only.
- Services publish events after state changes.
- Repository adapters translate persistence misses into `DomainException`.
- Domain entities and value objects enforce invariants.
- AI calls must have schema validation and fallback.
- Tests are required for new domain behavior.

## Commit Rule

Do not add `Co-Authored-By` lines.
