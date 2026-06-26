# AWS ECS Production Deployment

🌐 **English** | [한국어](./aws-ecs.ko.md)

CareerOS production is operated based on AWS ECS Fargate.

---

## Architecture Overview

```
Internet
    │
ALB (HTTPS 443)
    │
ECS Fargate (Task: careeros-app)
    ├── PostgreSQL  → Amazon RDS (db.t3.medium, Multi-AZ)
    ├── MongoDB     → MongoDB Atlas (M10, AWS ap-northeast-2)
    └── Redis       → Amazon ElastiCache (cache.t3.micro, cluster mode off)
```

---

## ECS Task Definition (Summary)

```json
{
  "family": "careeros-app",
  "cpu": "1024",
  "memory": "2048",
  "networkMode": "awsvpc",
  "containerDefinitions": [
    {
      "name": "app",
      "image": "${ECR_REPO}:${IMAGE_TAG}",
      "portMappings": [{ "containerPort": 8080 }],
      "environment": [
        { "name": "SPRING_PROFILES_ACTIVE", "value": "prod" }
      ],
      "secrets": [
        { "name": "POSTGRES_PASSWORD", "valueFrom": "arn:aws:ssm:...careeros/db/password" },
        { "name": "AES_SECRET_KEY",    "valueFrom": "arn:aws:ssm:...careeros/aes-key" }
      ],
      "logConfiguration": {
        "logDriver": "awslogs",
        "options": {
          "awslogs-group": "/ecs/careeros-app",
          "awslogs-region": "ap-northeast-2"
        }
      }
    }
  ]
}
```

---

## CI/CD Pipeline

```
GitHub Push → GitHub Actions
    ├── ./gradlew test
    ├── docker build -t ${ECR_REPO}:${GITHUB_SHA} .
    ├── docker push ${ECR_REPO}:${GITHUB_SHA}
    └── aws ecs update-service --force-new-deployment
```

Deployment Strategy: **Rolling update** (min healthy 50%, max 200%)

> [!IMPORTANT]
> **ECR Scan & Rollback Policy**: All production builds must pass ECR container vulnerability scanning. In the event of post-deployment incidents, reference the [High 5xx Error Rate Runbook](../../playbooks/high-error-rate.md) to perform a rollback to the previous task definition revision.

---

## Environment Variable Management

All secrets are managed using **AWS SSM Parameter Store (SecureString)**.

| Parameter | Description |
|---------|------|
| `/careeros/db/password` | RDS database password |
| `/careeros/aes-key` | GitHub token encryption key |
| `/careeros/jwt-secret` | JWT signing key |
| `/careeros/beanllm/api-key` | AI LLM API key |

> [!WARNING]
> **Parameter Synchronization Verification**: Always ensure that new parameter names or security keys are declared in AWS SSM Parameter Store *before* triggering an ECS service update. Missing parameters or invalid encryption formats will cause task launch failures, pushing the service into a bootloop cycle.

---

## Health Check

ALB Health Check: `GET /actuator/health` → 200  
ECS Container Health Check: 30s interval, replaced after 3 consecutive failures.

---

## Scaling

- **Desired count:** 2 (for high availability)
- **Auto Scaling:** +1 task when CPU exceeds 70%, up to 4 tasks max
- **Worker Task** (`match-recalculation-worker`): Dedicated ECS Service, Desired 1

---

[◀ Previous](../README.md) | [Main Index](../../README.md) | [Next ▶](atlas-vector-search-setup.md)
