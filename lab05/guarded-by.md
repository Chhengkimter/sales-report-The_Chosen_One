# Lab 05 · Guarded-By Table

| Class | Field | Guard | Why |
|-------|-------|-------|-----|
| `SynchronizedRunningTotals` | `rows`, `revenue`, `byCategory` | lock of `this` | all three change together in `add()` and must be read/updated atomically |
| `AtomicRunningTotals` | `rows` | `LongAdder` (atomic) | a high-contention counter incremented by every row |
| `AtomicRunningTotals` | `revenue` | `AtomicReference<BigDecimal>` (atomic CAS) | immutable `BigDecimal` updated atomically via `accumulateAndGet` without a lock |
| `AtomicRunningTotals` | `byCategory` | `ConcurrentHashMap` (`merge`) | concurrent per-key atomic updates without locking the whole map |
| `SharedBranchTotals` | `acc` | lock of `this` | wraps a mutable, non-thread-safe `BranchAccumulator`; both `add()` and `copy()` must hold the same lock |
| `SharedTotalsReportEngine` | `open` | `AtomicInteger` | tracks currently open files across concurrent worker threads with atomic increment/decrement |
| `SharedTotalsReportEngine` | `peakOpen` | `AtomicInteger` | records the maximum concurrent open files via atomic `accumulateAndGet(now, Math::max)` |
| `SharedTotalsReportEngine` | `openFiles` | `Semaphore(maxOpenFiles)` | bounds the number of concurrent file reads to `maxOpenFiles` permits |
| `SharedTotalsReportEngine` | `branches` (per-run local) | `ConcurrentHashMap` (`computeIfAbsent`) | ensures one shared `SharedBranchTotals` per branch is created atomically across tasks |
| `SharedTotalsReportEngine` | `invalidRows` (per-run local) | `ConcurrentLinkedQueue` | lock-free thread-safe collection for worker tasks to record invalid/failed rows |
| `SharedTotalsReportEngine` | `done` (per-run local) | `CountDownLatch` | one-shot barrier so the main thread waits until all file tasks finish before copying totals |
| `BranchLedger` | `revenue` | lock of `this` (plus global lock order in `RevenueCorrections.move`) | single-ledger reads/updates synchronize on `this`; two-ledger transfers lock the smaller branch code first to avoid deadlock |
