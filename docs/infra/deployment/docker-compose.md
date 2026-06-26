# Docker Compose Setup

🌐 **English** | [한국어](./docker-compose.ko.md)

Container configurations for local development and integration testing.

---

## Service Configuration

```yaml
# docker-compose.yml (Summary)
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

## Execution

```bash
# Run dependency services only (Run Spring Boot app inside IDE)
docker compose up postgres mongodb redis -d

# Run the full stack locally
docker compose up -d

# Follow application container logs
docker compose logs -f app

# Shutdown and prune volumes (resets databases)
docker compose down -v
```

---

## Environment Variables

Create a `.env` file at the project root:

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
> **Secrets Exposure Hazard**: The `.env` file holds plaintext passwords and API keys for local infrastructure. It must never be committed to Git version control. Verify that it is properly covered by `.gitignore` rules before pushing any local edits.

---

## Flyway Migration

Runs automatically upon application startup. SQL migrations inside the `src/main/resources/db/migration/` directory are executed sequentially according to their `V*.sql` version naming schema.

```bash
# Check migration status
./gradlew flywayInfo

# Reset local database and re-apply migrations
docker compose down -v && docker compose up postgres -d
./gradlew flywayMigrate
```

> [!IMPORTANT]
> **Immutable Flyway Migration Scripts**: Modifying an already executed migration file (`V*.sql`) alters its checksum and triggers startup failures. If schema alterations are required, always create a new versioned migration script (e.g. `V1.1__add_new_column.sql`) instead of editing existing files.

---

[◀ Previous](atlas-vector-search-setup.md) | [Main Index](../../README.md) | [Next ▶](../monitoring/logging-fields.md)
