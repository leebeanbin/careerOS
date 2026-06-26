# Atlas Vector Search Setup Guide

🌐 **English** | [한국어](./atlas-vector-search-setup.ko.md)

CareerOS uses MongoDB Atlas Vector Search for semantic job matching and candidate graph similarity. This guide covers the required index definitions.

## Prerequisites

- MongoDB Atlas cluster (M10+)
- Atlas Search enabled on the cluster

## Indexes

### 1. `jobs` collection

Create a vector search index named `job_embedding_index`:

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

Used by `MongoJobRepository.findSimilarJobs()` and `GET /api/v1/jobs?semantic=true`.

### 2. `candidate_graphs` collection

Create a vector search index named `candidate_graph_embedding_index`:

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

Used by `CandidateGraphRepository` for profile similarity queries.

## Creating Indexes via Atlas UI

1. Go to **Atlas** → **Browse Collections** → select the database → select collection
2. Click **Search Indexes** → **Create Search Index**
3. Select **Atlas Vector Search** (not Atlas Search)
4. Paste the JSON definition above → **Create**

Index builds are asynchronous; allow a few minutes before querying.

## Creating Indexes via Atlas CLI

```bash
atlas clusters search indexes create \
  --clusterName <cluster> \
  --db careeros \
  --collection jobs \
  --file docs/atlas-indexes/job_embedding_index.json
```

## Local Development

No Atlas index is required for local development.

- `StubEmbeddingClient` (`@ConditionalOnMissingBean`) returns a zero vector — queries fall back to the text search path in `MongoJobRepository.findSimilarJobs()` (empty-list fallback already implemented).
- `semantic=true` calls `embeddingClient.embed()`, which succeeds with the stub, then hits `$vectorSearch`. Without a real index the aggregation returns no results and the service falls back to text search (log warning path in `JobServiceImpl.searchJobsSemantic()`).

## Production Configuration

```yaml
app:
  ai:
    provider: openai
    api-key: ${OPENAI_API_KEY}
    model:
      embedding: text-embedding-3-small  # 1536 dimensions
```

When `OPENAI_API_KEY` is set, `OpenAiEmbeddingClient` is activated via `@ConditionalOnMissingBean` in `AiConfig`. The embedding dimension (1536) must match the index definition above.

## Dimension Reference

| Model | Dimensions |
|---|---|
| `text-embedding-3-small` | 1536 |
| `text-embedding-3-large` | 3072 |
| `text-embedding-ada-002` | 1536 |

If you change the embedding model, recreate the index with the correct `numDimensions`.

---

[◀ Previous (Local Docker Setup)](docker-compose.md) | [Next (AWS ECS Deployment) ▶](aws-ecs.md)
