# ADR-001: PostgreSQL + MongoDB Hybrid Strategy

🌐 **English** | [한국어](./ADR-001-postgresql-mongodb-hybrid.ko.md)

* **Status:** Accepted
* **Date:** 2025-11
* **Author(s):** leebeanbin

---

## Context & Problem Statement

CareerOS needs to store two types of data with distinct characteristics:

1. **User Account Data** — Structured data requiring email uniqueness constraints and transactional guarantees.
2. **Career Domain Data** — Unstructured/flexible schema data, such as AI analysis results (nested documents), 1536-dimensional embedding vectors, and job postings with varying schemas depending on the source.

Choosing a single database solution would introduce major trade-offs for either side.

> [!NOTE]
> Forcing a single database model (RDB-only or NoSQL-only) causes a direct conflict between the transactional/uniqueness constraints of the authentication module and the hierarchical/flexible schema requirements of the AI domain.

---

## Decision Drivers

* Email uniqueness constraint + password authentication — Requires RDBMS transactional guarantees.
* AI analysis results, embedding vectors — Requires MongoDB's flexible schema and Atlas Vector Search.
* Job posting raw payloads (`rawPayload`) and normalization results — Schemas vary depending on the source.
* Development velocity — Manage User accounts with JPA (PostgreSQL) and handle the rest using MongoRepository.

---

## Considered Options

1. **PostgreSQL Only** — Manage all data in RDB.
2. **MongoDB Only** — Manage all data in Document DB.
3. **PostgreSQL (User) + MongoDB (Rest)** ← Selected

---

## Decision Outcome

Chosen Option: **Option 3 (Hybrid)**.

Only the `users` table is kept in PostgreSQL and managed with JPA + Flyway.
The remaining 21 collections (job postings, resumes, matchings, graphs, etc.) are all stored in MongoDB.

References between domains are linked using only `userId` (Long, PostgreSQL PK) and `jobId` (String, MongoDB ObjectId).

> [!IMPORTANT]
> **Application-Level Data Integrity**: There are no physical database-level Foreign Key constraints between PostgreSQL and MongoDB. Therefore, domain boundary data integrity (e.g., Cascade Delete) must be managed programmatically at the application level via events or transactions.

### Consequences

* **Positive:**
  - User authentication and authorization are securely handled using RDB transactions + Unique constraints.
  - AI analysis results (`ResumeAnalysisResult`) and embedding vectors (`List<Double>` 1536-dim) are naturally stored in MongoDB.
  - Semantic search for similar job postings is enabled via MongoDB Atlas Vector Search.
  - Favorable for storing raw payloads from varying sources (Greenhouse, Lever, etc.).
* **Negative/Trade-offs:**
  - Need to manage two databases (increases operational complexity).
  - Cannot perform joins between User and domain data → queried by `userId` at the application level.
  - MongoDB transactions are not used (primarily single-document save operations — supplemented by event patterns at the service level).

---

## Options Comparison Matrix

| Criteria | PostgreSQL Only | MongoDB Only | PostgreSQL + MongoDB |
|---|---|---|---|
| **Transactional Guarantees** | ✅ Fully Supported | ⚠️ Limited | ✅ User Domain Fully Supported |
| **Vector Search** | ❌ Requires pgvector | ✅ Atlas Vector Search | ✅ MongoDB Utilized |
| **Flexible Schema** | ❌ Migration Required | ✅ Free/Flexible | ✅ MongoDB Domain Free/Flexible |
| **Operational Complexity** | Low | Low | High (2 databases) |
| **Embedding Storage** | ⚠️ ARRAY type | ✅ Native array | ✅ |

---

[◀ Previous](../backend/database/erd.md) | [Main Index](../../README.md) | [Next ▶](ADR-002-jwt-redis-token.md)
