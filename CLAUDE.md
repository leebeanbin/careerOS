# CareerOS Agent Rules

This repository uses a wiki-first workflow inspired by Andrej Karpathy-style context engineering: keep durable project knowledge in the repo so humans and AI agents can load the right context before changing code.

Before writing any code, modifying documentation, or running tests, you MUST load and follow the central conventions index:

- **Conventions & Rules Index:** [wiki/conventions.md](file:///Users/leebeanbin/Downloads/careerOS/wiki/conventions.md)
- **Agent Task Routing Table:** [wiki/agent-tasks.md](file:///Users/leebeanbin/Downloads/careerOS/wiki/agent-tasks.md)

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
