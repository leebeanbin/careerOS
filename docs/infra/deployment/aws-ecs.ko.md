# AWS ECS 프로덕션 배포

🌐 [English](./aws-ecs.md) | **한국어**

CareerOS 프로덕션은 AWS ECS Fargate 기반으로 운영됩니다.

---

## 아키텍처 개요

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

## ECS Task 정의 (요약)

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

## CI/CD 파이프라인

```
GitHub Push → GitHub Actions
    ├── ./gradlew test
    ├── docker build -t ${ECR_REPO}:${GITHUB_SHA} .
    ├── docker push ${ECR_REPO}:${GITHUB_SHA}
    └── aws ecs update-service --force-new-deployment
```

배포 전략: **Rolling update** (최소 healthy 50%, 최대 200%)

---

## 환경변수 관리

모든 시크릿은 **AWS SSM Parameter Store (SecureString)** 로 관리합니다.

| 파라미터 | 설명 |
|---------|------|
| `/careeros/db/password` | RDS 비밀번호 |
| `/careeros/aes-key` | GitHub 토큰 암호화 키 |
| `/careeros/jwt-secret` | JWT 서명 키 |
| `/careeros/beanllm/api-key` | AI API 키 |

---

## 헬스체크

ALB 헬스체크: `GET /actuator/health` → 200  
ECS 컨테이너 헬스체크: 30s interval, 3회 실패 시 교체

---

## 스케일링

- **Desired count:** 2 (가용성)
- **Auto Scaling:** CPU 70% 초과 시 +1, 최대 4개
- **Worker 태스크** (`match-recalculation-worker`): 별도 ECS Service, Desired 1

---

[◀ 이전](atlas-vector-search-setup.ko.md) | [메인 인덱스](../../README.ko.md) | [다음 ▶](../monitoring/logging-fields.ko.md)
