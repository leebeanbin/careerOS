# 분류 체계 API 명세서

🌐 [English](./taxonomy.md) | **한국어**

기본 URL: `/api/v1/taxonomy`

---

## 엔드포인트 목록

| HTTP 메서드 | 엔드포인트 | 상태코드 | 인증 필요 | 설명 |
|--------|----------|--------|------|-------------|
| GET | `/skills` | 200 | — | 정규화된 마켓 스킬 검색. 쿼리: `q` (접두사 자동완성 검색), `category`, `size` |
| GET | `/role-categories` | 200 | — | 직군 분류 카테고리 enum 목록 조회 |
| GET | `/countries` | 200 | — | 지원 국가 코드(ISO 국가 표준 코드) 목록 조회 |

### 스킬 항목 데이터 예시 (Skill)

```json
{
  "id": "skill-python",
  "name": "Python",
  "aliases": ["python3", "py"],
  "category": "LANGUAGE"
}
```

### 스킬 카테고리 목록

| 카테고리 구분 | 예시 기술 스택 |
|----------|------|
| `LANGUAGE` | Python, Java, TypeScript |
| `FRAMEWORK` | Spring Boot, FastAPI, Next.js |
| `DATABASE` | PostgreSQL, MongoDB, Redis |
| `CLOUD` | AWS, GCP, Azure |
| `TOOL` | Docker, Kubernetes, Terraform |
| `ETC` | 기타 분류 |

### 직군 카테고리 (RoleCategory)

```json
["BACKEND", "FRONTEND", "FULLSTACK", "MOBILE", "DATA", "DEVOPS", "SECURITY", "UNKNOWN"]
```

---

## 제공 목적

분류 체계(Taxonomy) API는 프론트엔드의 사용자 입력 자동완성 UI 구성용 소스를 공급하며, 동시에 백엔드 적합도 산정 로직의 **표준 정규화 키(Normalization Key)**를 정의합니다.
이력서 분석이나 GitHub 저장소 스캔 도중 추출되는 날것의 텍스트 스킬명들은 반드시 이 표준 분류 사전을 거쳐 표준 ID로 정규화되어 데이터 정합성을 유지합니다.

---

[◀ 이전 (알림 API 레퍼런스)](notification.ko.md) | [다음 (감사 로그 API 레퍼런스) ▶](audit.ko.md)
