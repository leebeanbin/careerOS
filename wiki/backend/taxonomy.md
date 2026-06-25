# Taxonomy Domain

## 도메인 책임

스킬(SkillTaxonomy)과 역할(RoleTaxonomy) 표준 정의 제공.  
모든 도메인이 스킬명 정규화 시 이 데이터를 참조.

---

## API 표면

| Method | Endpoint | 응답코드 | 인증 | 설명 |
|--------|----------|---------|------|------|
| GET | `/api/v1/taxonomy/skills` | 200 | 필요 | 전체 스킬 목록 (skillId, name, category) |
| GET | `/api/v1/taxonomy/roles` | 200 | 필요 | 전체 역할 카테고리 목록 (roleCategoryId, name) |

쓰기 API 없음 — 택소노미는 `DataInitializer`로 시드 데이터 삽입 후 운영 스크립트로만 변경.

---

## 엔티티 구조

### SkillTaxonomy (`skill_taxonomy` collection)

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

- `aliases` 필드에 `@Indexed` — `findByAliasIgnoreCase` 쿼리 사용
- 시드 데이터: 32개 스킬 (LANGUAGE, BACKEND_FRAMEWORK, DATABASE, INFRA, FRONTEND, MOBILE, DATA, AI_ML)

### RoleTaxonomy (`role_taxonomy` collection)

```json
{
  "roleCategoryId": "role_backend_engineer",
  "name": "Backend Engineer",
  "coreSkills": ["skill_java", "skill_spring_boot", "skill_sql"],
  "commonSkills": ["skill_redis", "skill_docker"],
  "relatedRoles": ["role_cloud_engineer"]
}
```

- 시드 데이터: 10개 역할 (BACKEND/FRONTEND/FULLSTACK/MOBILE/CLOUD/DATA/ML/DEVOPS_ENGINEER + QA + UNKNOWN)

---

## 핵심 플로우

```
TaxonomyService.findSkillByAlias(rawName)
  → SkillTaxonomyRepository.findByAliasIgnoreCase(rawName)
  → Optional<SkillTaxonomy>

사용처:
  - CandidateGraphBuilder.buildGithubSkills() — GitHub 스킬명 → SkillTaxonomy 매핑
    (per skill 1 쿼리 N+1 → wiki/backend/candidate.md TODO #1)
  - JobNormalizer — AI 추출 스킬명 정규화
  - ResumeAnalyzer — 이력서 스킬명 정규화
```

---

## 운영 주의사항

### A. 동시성 / 분산 환경

- **읽기 전용**: 쓰기 없음. 동시성 문제 없음.
- **택소노미 변경 시**: 전체 CandidateGraph rebuild 필요 → 운영 배치 절차 별도 필요 (candidate.md TODO #4 참조)

### B. DB / 쿼리 성능

| 쿼리 | 인덱스 | 비고 |
|------|--------|------|
| `findAll()` (SkillTaxonomy) | — | listSkills() — 현재 32개, 소량이라 컬렉션 스캔 허용 ✅ |
| `findAll()` (RoleTaxonomy) | — | listRoles() — 현재 10개 ✅ |
| `findByAliasIgnoreCase(rawName)` | `aliases @Indexed` ✅ | CandidateGraphBuilder에서 per-skill 호출 — N+1 |

**N+1 위험**: `CandidateGraphBuilder`가 GitHub 스킬마다 `findByAliasIgnoreCase` 1회 호출.  
해결책: `findAllByAliasIn(List<String>)` 배치 조회 → candidate.md TODO #1 참조.

**OOM 위험**: `findAll()` 호출 — 택소노미 규모가 수백/수천으로 증가 시 전체 메모리 로드 위험.  
현재 규모(32+10)에서는 문제 없음. 확장 시 페이지네이션 또는 캐시 적용 권장.

### C. 캐시 전략

`@Cacheable` 적용 완료 ✅ — `listSkills()` → `"taxonomy:skills"`, `listRoles()` → `"taxonomy:roles"`.

- 택소노미 변경 시 `@CacheEvict` 필요 (현재 DataInitializer 기반 시드 데이터 → 운영 중 변경 빈도 낮음)
- 현재 규모(32+10)에서 캐시 없이도 빠르나, 모든 rebuild 경로에서 참조하므로 캐시 유지 권장

### D. 외부 의존성 장애 격리

- **DataInitializer**: 애플리케이션 시작 시 시드 데이터 삽입. MongoDB 장애 시 앱 시작 실패.
- 별도 외부 의존성 없음.

### E. 메모리 / 스레드

- `listSkills()`: `findAll()` → 전체 스킬 리스트 → `.stream().map().toList()` 정적 변환. 현재 규모 안전.

### F. 보안 / 데이터 무결성

| 항목 | 상태 |
|------|------|
| 인증 필요 | `anyRequest().authenticated()` — 택소노미 목록도 로그인 필요 ✅ |
| 쓰기 API 없음 | Admin UI/스크립트 직접 DB 접근 — 권한 관리 별도 필요 |
| 시드 데이터 무결성 | DataInitializer — `isEmpty()` 체크 후 삽입 (idempotent) ✅ |

---

## 테스트 커버리지 매트릭스

| 테스트 클래스 | 유형 | 커버 시나리오 |
|--------------|------|--------------|
| `TaxonomyIntegrationTest` | Integration (Testcontainers) | listSkills 200 + 32개 시드 검증, listRoles 200 + 10개 시드 검증 |
| `TaxonomyControllerTest` | WebMvcTest | listSkills 200, listRoles 200, 빈 목록 200 |

### 커버리지 갭

| 누락 시나리오 | 우선순위 |
|--------------|---------|
| `findByAliasIgnoreCase` 케이스 무관 매칭 (Spring Boot vs springboot) | 중 |
| `findAllByAliasIn` 배치 조회 (N+1 해결 후) | 중 |
| 택소노미 캐시 히트/미스 (`@Cacheable("taxonomy:skills/roles")` 적용됨 — 단위 테스트 부재) | 낮음 |

---

## 알려진 제약 및 TODO

| # | 제약 | 영향 | 권장 조치 |
|---|------|------|-----------|
| 1 | `findByAliasIgnoreCase` N+1 (호출처: CandidateGraphBuilder) | CandidateGraph rebuild 성능 저하 | `findAllByAliasIn(List<String>)` 배치 조회 메서드 추가 |
| 2 | `findAll()` — 택소노미 대규모 확장 시 OOM | 전체 스킬/역할 메모리 로드 | `@Cacheable` 적용 완료 ✅. 수백 건 이상으로 확장 시 커서 페이지네이션 추가 고려 |
| 3 | 택소노미 변경 시 전체 rebuild 운영 절차 없음 | 스킬 추가/삭제 후 기존 CandidateGraph 불일치 | 배치 rebuild 스크립트 + 진행률 추적 |
