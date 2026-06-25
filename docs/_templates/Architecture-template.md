# Architecture Specification: [System/Component Name]

> [Short, high-level overview of the architectural block]

---

## 1. Context & Goals

[What problems does this architecture solve? What are the requirements and constraints?]

---

## 2. System Diagram

![System Diagram](file:///Users/leebeanbin/Downloads/careerOS/docs/diagrams/[diagram-file].png)

[Brief narrative explaining the diagram flow]

---

## 3. Core Components

| Component | Responsibility | Technology |
|---|---|---|
| **[Component A]** | [Responsibility A] | [Tech A] |
| **[Component B]** | [Responsibility B] | [Tech B] |

---

## 4. Sequence & Data Flow

[Describe sequence flows or embed Mermaid diagrams]

```mermaid
sequenceDiagram
    participant User
    participant Controller
    participant Service
    participant Database

    User->>Controller: Request
    Controller->>Service: Call
    Service->>Database: Query
    Database-->>Service: Result
    Service-->>Controller: Return DTO
    Controller-->>User: ApiResponse
```

---

## 5. Deployment Model

[Where does this component run? E.g., standalone task, AWS ECS, Redis cache cluster, S3]

---

## 6. Trade-offs & Alternatives

* **Decision:** [Selected option]
* **Alternative Considered:** [Alternative option]
* **Why Selected:** [Justification and trade-offs]
