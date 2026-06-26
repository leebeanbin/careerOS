# Runbook: GitHub Sync Stuck / Not Completing

🌐 **English** | [한국어](./github-sync-stuck.ko.md)

**Symptoms:** `syncStatus = RUNNING` status persists for several minutes or more. Users report that synchronization is not completing.

---

## 1. Situation Assessment

```bash
# Check sync status for a specific user (direct DB query)
# MongoDB: db.github_sync_status.find({ userId: <userId>, status: "RUNNING" })

# Check Worker logs (recent 15 minutes)
aws logs tail /ecs/careeros-app --filter-pattern "GithubSyncWorker" --since 15m

# Check Redis queue
redis-cli LLEN careeros:queue:github-sync
redis-cli LRANGE careeros:queue:github-sync:inflight 0 -1
```

---

## 2. Root Cause Classification

| Symptom | Root Cause |
|------|------|
| Message stuck in inflight queue | Worker crashed during processing → [3a] |
| GitHub API 503/rate-limit logs | GitHub API outage/throttling → [3b] |
| Distributed lock not released (`lock:github-sync:*`) | Worker terminated abnormally, leaving the lock orphaned → [3c] |

---

## 3. Mitigation Actions

### 3a. Requeue Stuck Message from Inflight

```bash
# Move from inflight back to main queue (RPOPLPUSH reverse)
MSG=$(redis-cli RPOPLPUSH careeros:queue:github-sync:inflight careeros:queue:github-sync)
echo "Requeued: $MSG"
```

### 3b. GitHub API Failure

Check GitHub Status (https://www.githubstatus.com).  
The status will remain `RUNNING` until GitHub services recover. Verify the automatic retry logic.

### 3c. Force Release Distributed Lock

```bash
# Check and delete the lock key for the specific user
redis-cli KEYS "lock:github-sync:*"
redis-cli DEL "lock:github-sync:<userId>"
```

> [!WARNING]
> **Distributed Lock Deletion Hazards**: Deleasing a lock while a worker is still running can result in duplicate sync workflows executing simultaneously for the same user. This will corrupt candidate graphs and exhaust GitHub API limits. Always verify ECS logs to confirm that the previous sync thread has terminated before deleting the lock.

Guide the user to request synchronization again after releasing the lock.

---

## 4. Force Failure Status on RUNNING syncStatus

> [!IMPORTANT]
> **User UX Status Reconciliation**: When a sync status stays `RUNNING` indefinitely, the frontend UI keeps rendering a loading spinner, blocking the user. Manually updating the status to `FAILED` is required so that the "Retry" button is enabled on their dashboard.

```js
// MongoDB
db.github_sync_status.updateOne(
  { syncId: "<syncId>" },
  { $set: { status: "FAILED", completedAt: new Date() } }
)
```

---

## 5. Post-Incident Follow-up

1. Review whether the distributed lock leaseTime (30s) is sufficient compared to actual execution times.
2. Review implementing an automatic recovery mechanism for inflight messages on Worker crash.
3. Add monitoring for GitHub API rate limits.

---

[◀ Previous](match-recalculation-backlog.md) | [Main Index](../../README.md) | [Next ▶](../backend/security/security-config.md)
