# Docker Compose 환경 설정

🌐 [English](./docker-compose.md) | **한국어**

로컬 개발 환경 구축 및 통합 테스트용 컨테이너 구성 정의서입니다.

---

## 서비스 구성 정의

```yaml
# docker-compose.yml (서비스 정의 요약)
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

## 컨테이너 구동 및 조작

```bash
# 의존성 DB 서비스만 구동 (백엔드 앱은 IDE 또는 로컬 쉘에서 실행할 경우)
docker compose up postgres mongodb redis -d

# 로컬 개발 전체 스택 컨테이너 구동
docker compose up -d

# 백엔드 애플리케이션 컨테이너 실시간 로그 추적
docker compose logs -f app

# 컨테이너 종료 및 저장 데이터 볼륨 초기화
docker compose down -v
```

---

## 환경변수 주입 설정

프로젝트 루트 디렉토리에 `.env` 파일을 새로 생성하여 아래 내용을 정의해 줍니다:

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

> [!CAUTION]
> **보안 유출 주의**: `.env` 파일은 로컬 개발 환경용 시크릿 및 데이터베이스 비밀번호를 담고 있으므로 절대 Git 버전 관리에 포함되어서는 안 됩니다. 실수로 커밋할 경우 API 키와 보안 키가 외부에 노출될 수 있으므로 `.gitignore` 설정을 항상 확인하십시오.

---

## Flyway 마이그레이션

로컬에서 백엔드 어플리케이션이 구동될 때 DB 마이그레이션이 자동 수행됩니다. `src/main/resources/db/migration/` 폴더 내에 배치된 `V*.sql` 스크립트 파일명 규칙에 명시된 버전 순서대로 차례로 적용됩니다.

```bash
# 데이터베이스 마이그레이션 버전 적용 정보 조회
./gradlew flywayInfo

# 로컬 PostgreSQL 컨테이너를 완전 비우고 깨끗한 상태로 재생성하여 마이그레이션 수행
docker compose down -v && docker compose up postgres -d
./gradlew flywayMigrate
```

> [!IMPORTANT]
> **Flyway 스크립트 작성 주의사항**: 한 번 배포/적용된 Flyway 마이그레이션 파일(V*.sql)의 내용을 임의로 수정하면 해시값이 일치하지 않아 서버 구동 시 에러가 발생합니다. 스키마 변경이 필요할 경우 반드시 새로운 버전 번호(ex: `V1.1__add_new_column.sql`)를 부여하여 마이그레이션 스크립트를 추가해야 합니다.

---

[◀ 이전](atlas-vector-search-setup.ko.md) | [메인 인덱스](../../README.ko.md) | [다음 ▶](../monitoring/logging-fields.ko.md)
