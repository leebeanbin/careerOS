# GitHub Domain

## Purpose

Use GitHub as proof of developer skills.

## Connect Flow

```text
POST /api/v1/github/connect (mode=oauth)
  -> exchange code for GitHub access token (GithubRestClient.exchangeCodeForToken)
  -> encrypt token with AES-256-GCM (AesTokenEncryptor, key: app.github.token-encryption-key)
  -> upsert GithubProfile via reconnectOAuth() if profile exists, else createOAuth()
  -> publish GithubConnectedEvent
  -> GithubEventListener: audit GITHUB_CONNECTED + auto-queue sync

POST /api/v1/github/connect (mode=public)
  -> save GithubProfile.createPublic(connectedByOAuth=false, encryptedToken=null)
  -> publish GithubConnectedEvent
  -> GithubEventListener: audit GITHUB_CONNECTED + auto-queue sync
```

### Auto-sync on connect
`GithubEventListener.onGithubConnected()` creates a `GithubSyncStatus.queued(userId)` and enqueues
a message to `queue:github-sync`. This means every connect (or reconnect) triggers an immediate sync.
The user can also trigger additional syncs via `POST /api/v1/github/sync`.

## Sync → Analysis Flow

```text
GithubSyncWorker (@Scheduled fixedDelay=500ms) consumes queue:github-sync
  -> GithubAnalysisServiceImpl.runSync(userId, syncId, force)
     -> load GithubSyncStatus, call start()
     -> load GithubProfile, decrypt token if OAuth
     -> GithubRestClient.fetchRepositories(username, token)
     -> for each RepositorySnapshot:
          RepositoryFilter.shouldInclude() → skip if fork / size<5KB / HTML/CSS language
          find or create GithubRepositoryAnalysis
          if !analysis.included → excluded
          GithubRestClient.fetchRepositoryFiles(token, owner, name)  [TARGET_FILES list]
          compute SHA-256 content hash from file SHAs
          if unchanged && !force → markSkipped()
          else: run all analyzers → aggregate SkillFinding.skillName (distinct)
                markAnalyzed(skills, contentHash)
     -> syncStatus.complete()
     -> profile.markSynced()
     -> publish GithubSyncedEvent
        -> CandidateEventListener.onGithubSynced()
           -> CandidateGraphBuilder.rebuild(userId, null)
              -> merges resumeSkills + githubSkills
              -> publish CandidateGraphUpdatedEvent
```

### Content hash
`computeContentHash()` concatenates all `GithubRepositoryFile.sha()` values with `,`, then SHA-256 hashes the result, returning base64. This allows idempotent re-sync (skip unchanged repos).

## Analyzer Classes

| Class | Files | Returns |
|---|---|---|
| `DependencyAnalyzer` | build.gradle / pom.xml / package.json / requirements.txt | STRONG findings (Gradle, Maven, Spring Boot, JPA, Node.js, React, Python, etc.) |
| `DockerAnalyzer` | Dockerfile → Docker STRONG; docker-compose.yml → Docker STRONG + Docker Compose MODERATE | |
| `WorkflowAnalyzer` | .github/workflows/*.yml → GitHub Actions MODERATE; kubectl → Kubernetes; aws/ecr/ecs → AWS | |
| `ReadmeAnalyzer` | README.md keyword scan | WEAK findings (Kubernetes, Terraform, Elasticsearch, Prometheus, etc.) |

All implement `RepositoryFileAnalyzer.analyze(fullName, files) → List<SkillFinding>`.  
`SkillFinding` is `record(String skillName, EvidenceStrength strength)`.

## Gradle Pattern Keys (DependencyAnalyzer)

`data-jpa`, `data-mongodb`, `data-redis` detect Spring Boot starters (`spring-boot-starter-data-*`).
Do not use `spring-data-*` — the artifact names use `data-*` after the `starter-` prefix.

## GithubRepositoryAnalysis.skills

Stored as `List<String>` (distinct skill names, no strength). Strength information is lost after persistence — use `EvidenceStrength.STRONG` when creating `CandidateSkill` from GitHub evidence in `CandidateGraphBuilder.buildGithubSkills()`.

## CandidateGraph merge strategy

`CandidateGraphBuilder.rebuild()` merges resume skills and GitHub skills:
- Resume skills take priority (higher confidence 0.7 vs 0.6 for GitHub)
- GitHub skills that do not appear in the resume are added with `SkillEvidence.fromGithub(repoName, STRONG)`
- Duplicate detection is case-insensitive by skillName

## Evidence Files

```text
build.gradle
pom.xml
package.json
requirements.txt
pyproject.toml
go.mod
Dockerfile
docker-compose.yml
.github/workflows/*
```

## Disconnect Flow

```text
DELETE /api/v1/github/connect
  -> load GithubProfile for userId (throws GITHUB_NOT_CONNECTED if absent)
  -> profile.disconnect() — nulls encryptedToken only
  -> save GithubProfile
  -> publish GithubDisconnectedEvent
  -> GithubEventListener: audit GITHUB_DISCONNECTED (no sync queued)
```

Rules:
- Existing `GithubRepositoryAnalysis` records are retained — analysis evidence survives a disconnect.
- Candidate Graph is NOT invalidated automatically; stale evidence remains until the user reconnects and re-syncs.
- The encrypted token must be overwritten with null, not merely flagged as deleted.

## Sync Status Poll

```text
GET /api/v1/github/sync/{syncId}
  -> load GithubSyncStatus by syncId, assert ownership (userId)
  -> return GithubDto.SyncStatusResponse { syncId, status, analyzedCount, skippedCount, failedCount, excludedCount, startedAt, completedAt }
```

`status` values: `QUEUED`, `IN_PROGRESS`, `COMPLETED`, `FAILED`.

Clients poll this endpoint after triggering a sync (`GithubConnectedEvent`) to display progress.
The sync run record is created by `GithubSyncWorker` at the start of each sync job.

## Rules

- Do not infer a skill without evidence.
- Cache analysis by repository content hash.
- OAuth tokens must be encrypted at rest (AES-256).
- Encrypted token field is `encryptedToken` — never log or expose the plaintext.
- `PUBLIC_USERNAME` mode has rate limit risk — use unauthenticated GitHub API (60 req/hr).
- `OAUTH` mode uses authenticated API (5000 req/hr).
