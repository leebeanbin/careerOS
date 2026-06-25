# CareerOS LLM Integration Guidelines

This guide defines how to integrate and call AI/LLM providers in the CareerOS platform.

---

## 1. Context and Prompt Management
- Prompt behavior and prompt templates must be documented in `wiki/backend/ai.md`.
- Prompt changes require tests or mock fixtures to verify they parse correctly.

---

## 2. API Communication Rules

- **Structured Output:** Prefer provider structured output mode (JSON schema enforcement at the API level) over regex/string-slice extraction. Use string parsing only as a last resort.
- **Type Coercion:** All numeric and boolean fields from AI responses must be coerced to the correct type — never assume `"0.9"` (string) will not appear where `0.9` (float) is expected.

---

## 3. Fallbacks and Resilience

- AI calls must have schema validation and fallback.
- AI failure must have fallback or explicit failed state.
- If the AI model fails or times out, degrade gracefully using a rule-based algorithm (e.g. `FallbackAdvisorReportGenerator`).
