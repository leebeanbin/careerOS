# DL-004: Local Dev Memory Budget (Ollama concurrency + Docker Desktop VM)

🌐 **English** | [한국어](./DL-004-local-dev-memory-budget.ko.md)

* **Date:** 2026-07
* **Status:** Decided

---

## Decision

On a 16GB local dev machine, explicitly cap two resource knobs instead of leaving them on auto-detected defaults:

- **Ollama**: `OLLAMA_NUM_PARALLEL=1`, `OLLAMA_MAX_LOADED_MODELS=2`, `OLLAMA_MAX_QUEUE=128` (matches actual usage: one chat model + one embedding model, both kept resident via `keep_alive=-1`; no real parallel-inference capacity on this hardware anyway).
- **Docker Desktop VM memory**: reduce from its auto default (~50% of host RAM) to ~3GB, set via Docker Desktop's Settings → Resources UI (no safe file-based override was found for this Docker Desktop version — see Background).

This is an **infrastructure/ops configuration decision, not application code**. No memory-pressure-detection or backpressure logic was added to careerOS itself.

---

## Background

Ollama's runner process appeared to "hang" twice in one session — `/api/tags` (a trivial, model-independent endpoint) became fully unresponsive for 60+ seconds, with the runner process showing near-zero CPU usage. Low CPU + total unresponsiveness is the signature of a process blocked on page-in from swap, not a genuine compute stall.

Live measurement confirmed this: `sysctl vm.swapusage` showed **12.6GB of 14.3GB swap in use** on a 16GB machine. Root cause: `docker system info` showed Docker Desktop's Linux VM alone allocated **7.65GB**, and Ollama's two resident models (qwen3:8b + qwen3-embedding:0.6b) added another ~6GB — **13.65GB committed before macOS itself, the JVM, Gradle daemons, or the Next.js dev server get anything**, on a 16GB machine.

This connects to an earlier decision in this project's history: local embedding model sizing (qwen3-embedding:0.6b vs 8b) was chosen specifically for the 16GB constraint, but that sizing exercise happened *before* beanllm was containerized — Docker Desktop's own VM overhead wasn't part of the memory budget at the time, and became a second large consumer only after later moving beanllm into Docker.

---

## Why not application-level logic

Considered and rejected: detecting OS-level swap pressure from inside the careerOS JVM and throttling AI calls in response.

- The pressure comes from **separate OS processes** (Docker's VM, Ollama's model runner) — a JVM has no reliable, portable way to observe host-level swap usage, and anything built to do so on macOS specifically would not translate to other environments this runs in.
- careerOS's own request concurrency was already ruled out as a contributing factor: `AsyncConfig.eventExecutor` and every `@Scheduled` worker (`JobNormalizationWorker`, `MatchRecalculationWorker`, etc.) run on Spring's default single-threaded task scheduler — there is no code path where careerOS fires multiple concurrent AI calls at once. The pileup was purely OS-level memory contention between independently-running processes.
- The correct existing levers are Ollama's own admission-control settings (`OLLAMA_NUM_PARALLEL` / `OLLAMA_MAX_QUEUE` / `OLLAMA_MAX_LOADED_MODELS`) and Docker Desktop's resource limit — both already built for exactly this purpose. Writing custom Java code to reimplement what these existing settings already do would be the wrong altitude: a fragile, platform-specific workaround duplicating an existing, better-tested mechanism.

---

## Scope of Application

- `ollama serve` must be started with `OLLAMA_NUM_PARALLEL=1 OLLAMA_MAX_LOADED_MODELS=2 OLLAMA_MAX_QUEUE=128` set in the environment (not currently managed via `brew services`, started manually per dev session — no persistent launchd override configured).
- Docker Desktop memory limit: set manually via Settings → Resources → Memory (~3GB). No safe file-based override found for the installed Docker Desktop version; `settings-store.json` and every other file under `~/Library/Group Containers/group.com.docker/` and `~/Library/Application Support/Docker Desktop/` were searched and contain no `memoryMiB`-style key.

---

[◀ Previous](DL-003-branch-scoped-few-shot-memory.md) | [Main Index](../../README.md) | Next ▶ None
