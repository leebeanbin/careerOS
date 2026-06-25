# Docker Compose Setup

로컬 개발 환경 및 통합 테스트용 컨테이너 구성입니다.

---

## 서비스 구성

```yaml
# docker-compose.yml (요약)
services:
  postgres:
    image: postgres:16-alpine
    environment:
      POSTGRES_DB: careeros
      POSTGRES_USER: careeros
      POSTGRES_PASSWORD: ${POSTGRES_PASSWORD}
    ports: ["5432:5432"]
    volumes: [postgres_data:/var/lib/postgresql/data]

  mongodb:
    image: mongo:7.0
    environment:
      MONGO_INITDB_ROOT_USERNAME: careeros
      MONGO_INITDB_ROOT_PASSWORD: ${MONGO_PASSWORD}
    ports: ["27017:27017"]
    volumes: [mongo_data:/data/db]

  redis:
    image: redis:7.2-alpine
    command: redis-server --requirepass ${REDIS_PASSWORD}
    ports: ["6379:6379"]

  app:
    build: .
    depends_on: [postgres, mongodb, redis]
    environment:
      SPRING_DATASOURCE_URL: jdbc:postgresql://postgres:5432/careeros
      SPRING_DATA_MONGODB_URI: mongodb://careeros:${MONGO_PASSWORD}@mongodb:27017/careeros
      SPRING_DATA_REDIS_HOST: redis
    ports: ["8080:8080"]
```

---

## 실행

```bash
# 의존 서비스만 (앱은 IDE에서 실행)
docker compose up postgres mongodb redis -d

# 전체 스택
docker compose up -d

# 로그
docker compose logs -f app

# 종료 및 볼륨 삭제 (데이터 초기화)
docker compose down -v
```

---

## 환경변수

`.env` 파일을 루트에 생성하세요:

```bash
POSTGRES_PASSWORD=localdev
MONGO_PASSWORD=localdev
REDIS_PASSWORD=localdev
AES_SECRET_KEY=your-32-byte-base64-key
JWT_SECRET=your-jwt-secret
BEANLLM_API_KEY=your-api-key
GITHUB_CLIENT_ID=your-client-id
GITHUB_CLIENT_SECRET=your-client-secret
```

> `.env`는 `.gitignore`에 포함됩니다. 절대 커밋하지 마세요.

---

## Flyway 마이그레이션

앱 기동 시 자동 실행됩니다. `src/main/resources/db/migration/` 폴더의 `V*.sql` 파일 순서대로 적용됩니다.

```bash
# 마이그레이션 상태 확인
./gradlew flywayInfo

# 로컬 DB 완전 초기화 후 재적용
docker compose down -v && docker compose up postgres -d
./gradlew flywayMigrate
```

---

> 프로덕션 배포: [aws-ecs.md](aws-ecs.md)
