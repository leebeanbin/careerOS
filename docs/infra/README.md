# Infrastructure & Deployment Index

🌐 **English** | [한국어](./README.ko.md)

This directory holds configuration blueprints and manuals regarding deployment topologies, continuous integration, and observability dashboards.

---

## ☁️ [Deployment Topology](deployment/docker-compose.md)
- [Local Docker Blueprints](deployment/docker-compose.md) — Local MongoDB, Redis, PostgreSQL setup.
- [Production AWS Setup](deployment/aws-ecs.md) — Production Fargate task definitions, parameter stores, and scaling.
- [MongoDB Atlas Search Setup](deployment/atlas-vector-search-setup.md) — Cloud Atlas vector index configurations.

## 📊 [Monitoring & Logging](monitoring/logging-fields.md)
- [Structured Log Fields](monitoring/logging-fields.md) — Unified JSON layout specifications and MDC propagation.
- [Prometheus & Grafana](monitoring/grafana.md) — Scraping targets, panels, PromQL metrics, and alerting rules.

---

[◀ Previous (Architecture Decision Records)](../adr/ADR-007-deterministic-match-scoring.md) | [Main Index](../README.md) | [Next (AWS ECS Deployment) ▶](deployment/aws-ecs.md)
