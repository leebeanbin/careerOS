# Taxonomy Domain

## Purpose

Provide canonical skill and role definitions that all domains reference for normalization.

## Contents

### SkillTaxonomy

A canonical skill node:

```json
{
  "skillId": "skill_spring_boot",
  "name": "Spring Boot",
  "aliases": ["springboot", "Spring Boot 3"],
  "category": "BACKEND_FRAMEWORK",
  "relatedSkills": ["skill_spring", "skill_java"],
  "marketDemand": 0.72
}
```

### RoleTaxonomy

A canonical role category:

```json
{
  "roleCategoryId": "role_backend_engineer",
  "name": "Backend Engineer",
  "coreSkills": ["skill_java", "skill_spring_boot", "skill_sql"],
  "commonSkills": ["skill_redis", "skill_docker"],
  "relatedRoles": ["role_cloud_engineer"]
}
```

## Seed Data (DataInitializer)

`DataInitializer` runs on startup and inserts if empty:

### Skill categories

```text
BACKEND_FRAMEWORK   — Spring Boot, Django, Express, Rails, NestJS
LANGUAGE            — Java, Python, JavaScript, TypeScript, Go, Kotlin
DATABASE            — PostgreSQL, MySQL, MongoDB, Redis, Elasticsearch
INFRA               — Docker, Kubernetes, AWS, GCP, Azure, Terraform
FRONTEND            — React, Vue, Next.js, HTML/CSS
MOBILE              — Swift, Kotlin (Android), Flutter
DATA                — Pandas, Spark, Airflow, dbt
AI_ML               — PyTorch, TensorFlow, LangChain, Hugging Face
```

### Role categories (RoleCategoryId enum values)

```text
BACKEND_ENGINEER
FRONTEND_ENGINEER
FULLSTACK_ENGINEER
MOBILE_ENGINEER
CLOUD_ENGINEER
DATA_ENGINEER
ML_ENGINEER
DEVOPS_ENGINEER
UNKNOWN
```

## Rules

- All domains refer to `skillId` from SkillTaxonomy, never free-text strings, when possible.
- AI extractors must attempt to match raw skill names to taxonomy aliases.
- Unrecognized skills are stored as raw name; taxonomy match happens in normalization.
- `TaxonomyService.findSkillByAlias(rawName)` returns `Optional<SkillTaxonomy>`.
- Taxonomy changes require recalculation of all matches (see spec 05 section 21).
