# Lab 06 — Challenge: Back-Pressure with `Flow`

## Environment & Dataset
- **JDK:** Oracle Java 27 (`27.0.1.0.2+1-2`, HotSpot 64-Bit Server VM)
- **OS:** Microsoft Windows 11 Pro
- **Dataset:** `data/` generated with `SalesDataGenerator` (default month `2026-09`, 90 files, 5,000 rows/day, seed `42L`), totaling **449,905** rows and sequential revenue **`4072992.59`**.
- **Slow save simulation:** `Thread.sleep(1)` once per batch inside `FlowIngestion.slowSave()` (on Windows the actual sleep duration is slightly over 1 ms, ~2.3–2.6 ms per batch).

## 1. Flow vs Unbounded Comparison

| Heap | Mode | Rows | Revenue | Max Buffered | Wall (ms) | Peak Heap (MB) | Outcome |
| --- | --- | ---: | ---: | ---: | ---: | ---: | --- |
| Default | `flow` | 449,905 | 4072992.59 | 288 | 5,083 | 171 | OK |
| Default | `unbounded` | 449,905 | 4072992.59 | 269,264 | 4,480 | 275 | OK |
| `-Xmx48m` | `flow` | 449,905 | 4072992.59 | 288 | 4,543 | 35 | OK |
| `-Xmx48m` | `unbounded` | 449,905 | 4072992.59 | 265,168 | 4,735 | 70 | OK (tight GC) |
| `-Xmx32m` | `flow` | 449,905 | 4072992.59 | 288 | 4,722 | 29 | OK |
| `-Xmx32m` | `unbounded` | — | — | — | — | — | `OutOfMemoryError: Java heap space` |

*Note: `peak heap` sums `MemoryPoolMXBean.getPeakUsage().getUsed()` across all heap memory pools, so it can exceed `-Xmx`.*

### Observations
- Both modes produce the exact sequential total (`449,905` rows, revenue `4072992.59`) when they complete, and both take roughly 4.5–5.1 s on the default heap because the slow parser sets the pace.
- With `Flow`, `SubmissionPublisher.submit()` blocks when the buffer is full and `ParsingSubscriber` requests only one batch at a time via `subscription.request(batch)`. As a result, at most **288** rows are buffered at any time regardless of heap limit.
- Without back-pressure, the reader outpaces the parser and accumulates **265,168–269,264** rows in the `ConcurrentLinkedQueue`. On this JVM run, `unbounded` barely survived `-Xmx48m` (summed pool peaks of `70 MB`) but immediately crashed with `java.lang.OutOfMemoryError: Java heap space` at `-Xmx32m`, while `flow` still finished cleanly with `peak heap=29 MB` and `max buffered=288`.

```text
$ java -Xmx32m -cp target/classes edu.itc.salesreport.ingest.FlowIngestion unbounded data
Exception: java.lang.OutOfMemoryError thrown from the UncaughtExceptionHandler in thread "Thread-0"
Exception in thread "main" java.lang.OutOfMemoryError: Java heap space
    at java.base/java.io.BufferedReader.readLine(BufferedReader.java:366)
    at java.base/java.io.BufferedReader.readLine(BufferedReader.java:400)
    at edu.itc.salesreport.ingest.FlowIngestion.unbounded(FlowIngestion.java:140)
    at edu.itc.salesreport.ingest.FlowIngestion.main(FlowIngestion.java:170)
```

## 2. Batch Size and Publisher Buffer Experiments

All runs below used `FlowIngestion.withFlow(files, buffer, batch)` on the same 449,905-row dataset with default JVM heap settings.

### Varying `BATCH` (fixed `buffer = 256`)

| Buffer | Batch | Approx. Batches | Rows | Revenue | Max Buffered | Wall (ms) | Peak Heap (MB) |
| ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| 256 | 64 | 7,030 | 449,905 | 4072992.59 | 288 | 16,397 | 38 |
| 256 | 256 | 1,758 | 449,905 | 4072992.59 | 288 | 4,598 | 171 |
| 256 | 1024 | 440 | 449,905 | 4072992.59 | 288 | 1,816 | 170 |

*(Note: `batch=16` was also attempted but stopped after exceeding 3 minutes, since 28,120 `slowSave()` calls on Windows' timer granularity take several minutes.)*

### Varying Publisher Buffer (fixed `batch = 256`)

| Buffer | Batch | Rows | Revenue | Max Buffered | Wall (ms) | Peak Heap (MB) |
| ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| 32 | 256 | 449,905 | 4072992.59 | 36 | 4,574 | 158 |
| 256 | 256 | 449,905 | 4072992.59 | 288 | 4,598 | 171 |
| 1024 | 256 | 449,905 | 4072992.59 | 1,152 | 4,487 | 171 |

### Takeaways
- **Batch size** controls throughput when there is a fixed per-batch cost (`slowSave()`): going from `batch=64` to `batch=256` to `batch=1024` cuts the number of slow saves by 4× each time and reduces wall time from **16,397 ms** to **4,598 ms** to **1,816 ms**.
- **Publisher buffer size** controls how many unread rows can sit in memory: `max buffered` stayed strictly bounded and scaled with the configured buffer (`36` for `32`, `288` for `256`, `1,152` for `1024` — roughly `1.125 × buffer` due to `SubmissionPublisher`'s estimate including in-flight items). Wall time barely changed (~4.5–4.6 s) because the slow consumer remains the bottleneck.

## 3. Why Dropping Rows When the Buffer Is Full Would Be Wrong

Dropping rows when the buffer is full would silently corrupt the sales report because every CSV row represents a real financial transaction that contributes to branch totals, daily counts, and chain-wide revenue. Unlike approximate telemetry or live video frames where losing an occasional sample is acceptable, a sales report requires exact, reproducible accounting—dropping even a small percentage of rows under load would understate revenue, break reconciliation against the sequential baseline (`4072992.59`) and accounting ledgers, and hide data loss behind a seemingly successful run with no error. Back-pressure solves the memory problem without sacrificing correctness by slowing the reader down instead of discarding data.
