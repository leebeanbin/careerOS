# MongoDB Atlas 벡터 검색 설정 가이드

🌐 [English](./atlas-vector-search-setup.md) | **한국어**

CareerOS는 채용 공고 시맨틱 매칭 및 후보자 프로필 유사도 검색을 위해 MongoDB Atlas Vector Search를 활용합니다. 이 가이드는 관련 벡터 검색 인덱스를 정의하는 방법을 설명합니다.

## 사전 요구 사항

- MongoDB Atlas 클러스터 구성 (M10 등급 이상 권장)
- 클러스터 내 Atlas Search 활성화 확인

## 인덱스 사양 정의

### 1. `jobs` 컬렉션

`job_embedding_index` 라는 명칭의 벡터 검색 인덱스를 생성합니다:

```json
{
  "fields": [
    {
      "type": "vector",
      "path": "embedding",
      "numDimensions": 1536,
      "similarity": "cosine"
    }
  ]
}
```

- 사용처: `MongoJobRepository.findSimilarJobs()` 메서드 및 `GET /api/v1/jobs?semantic=true` API 호출 시 벡터 유사도 검색용 인덱스로 사용됩니다.

### 2. `candidate_graphs` 컬렉션

`candidate_graph_embedding_index` 라는 명칭의 벡터 검색 인덱스를 생성합니다:

```json
{
  "fields": [
    {
      "type": "vector",
      "path": "embedding",
      "numDimensions": 1536,
      "similarity": "cosine"
    }
  ]
}
```

- 사용처: `CandidateGraphRepository`에서 후보자 프로필 유사도 판정 쿼리를 수행할 때 사용됩니다.

## Atlas 콘솔 UI로 인덱스 생성하기

1. Atlas 콘솔에서 **Clusters** → **Browse Collections** 메뉴 진입 후 해당 데이터베이스 및 컬렉션을 선택합니다.
2. **Search Indexes** 탭을 클릭한 다음 **Create Search Index** 버튼을 클릭합니다.
3. 생성 방식으로 **Atlas Vector Search**를 선택합니다 (주의: Atlas Search가 아님).
4. 위 JSON 정의 스키마를 복사하여 에디터 폼에 붙여넣은 뒤 **Create Search Index** 버튼을 클릭해 완성합니다.

인덱스 빌드 프로세스는 비동기로 작동하므로 백그라운드 연산이 완료될 때까지 수 분 정도 대기해야 쿼리가 정상 작동합니다.

## Atlas CLI를 사용하여 생성하기

```bash
atlas clusters search indexes create \
  --clusterName <cluster> \
  --db careeros \
  --collection jobs \
  --file docs/atlas-indexes/job_embedding_index.json
```

## 로컬 개발 환경 (Local Development)

로컬 단독 환경에서는 복잡한 Atlas 벡터 검색 인덱스를 필요로 하지 않습니다.

- 로컬에서는 `StubEmbeddingClient` 가 주입되어 모든 텍스트 변환 시 0으로 채워진 빈 벡터(zero vector)를 반환합니다. 쿼리 수행 시 `MongoJobRepository.findSimilarJobs()` 에 미리 예외 구현해 둔 텍스트 기반 일반 검색으로 자동 안전하게 폴백됩니다.
- 로컬에서 `semantic=true` 검색 수행 시 스텁 객체가 정상 응답을 반환하여 `$vectorSearch` 스테이지가 구동되나, 실제 원격 인덱스가 없으므로 결과 건수 0건으로 리턴되고, 백엔드는 즉시 경고 로그를 남기며 일반 텍스트 매칭 검색으로 보정 처리합니다.

## 프로덕션 환경 설정 (Production Configuration)

```yaml
app:
  ai:
    provider: openai
    api-key: ${OPENAI_API_KEY}
    model:
      embedding: text-embedding-3-small  # 1536 dimensions
```

운영 환경 변수 `OPENAI_API_KEY` 가 주입되면 `OpenAiEmbeddingClient` 가 자동으로 활성화됩니다. 위 인덱스에 선언된 벡터 공간 치수(1536)와 실제 임베딩 모델의 차원이 일치해야 합니다.

## 임베딩 차원 레퍼런스

| 임베딩 모델 기종 | 차원 수 (Dimensions) |
|---|---|
| `text-embedding-3-small` | 1536 |
| `text-embedding-3-large` | 3072 |
| `text-embedding-ada-002` | 1536 |

중간에 임베딩 모델을 다른 기종으로 변경하게 된다면, 해당 모델에 맞춰 `numDimensions` 차원 수를 수정하여 벡터 검색 인덱스를 재성해야 합니다.

---

[◀ 이전 (로컬 Docker 설정)](docker-compose.ko.md) | [다음 (AWS ECS 배포 명세) ▶](aws-ecs.ko.md)
