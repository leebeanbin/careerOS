# Performance Guide: [Component/Use Case Name]

> [Short overview of the performance target and optimizations applied]

---

## 📊 Key Metrics

| Metric | Target | Actual (Before) | Actual (After) | Status |
|---|---|---|---|---|
| Latency (p99) | [e.g., <100ms] | [e.g., 450ms] | [e.g., 85ms] | [✅ Pass | ⚠️ Warning] |
| Throughput (RPS) | [e.g., >1000] | [e.g., 200] | [e.g., 1200] | [✅ Pass] |

---

## ⚡ Applied Optimizations

### 1. [Optimization A, e.g. Redis Caching]
* **Implementation details:** [What was done, e.g., TTL cache with key mapping]
* **Impact:** [How it affected performance, e.g., reduced DB load by 80%]

### 2. [Optimization B, e.g. Batch Ingestion]
* **Implementation details:** [e.g., bulk insert instead of loops]
* **Impact:** [e.g., execution time dropped from 30s to 2s]

---

## 📈 Benchmark Methodology & Results

### Environment
* **CPU:** [e.g., 4 vCPU]
* **RAM:** [e.g., 8GB]

### Load Test Command
```bash
# e.g., k6 run script.js
```
