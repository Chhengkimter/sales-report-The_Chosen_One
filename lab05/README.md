# Lab 05 · Thread Communication and Synchronization

## Files Added or Updated in Lab 05

| Path | Task | Purpose |
|------|------|---------|
| `src/main/java/edu/itc/salesreport/model/MonthlyReport.java` | Task 0 | Record holding monthly branch summaries, chain summary, and anomalies (fallback kit) |
| `src/main/java/edu/itc/salesreport/engine/BranchAccumulator.java` | Task 0 | Mutable, non-thread-safe per-branch accumulator (fallback kit) |
| `src/main/java/edu/itc/salesreport/engine/MonthFiles.java` | Task 0 | Helpers to list daily CSV files, read lines, and extract branch codes (fallback kit) |
| `src/main/java/edu/itc/salesreport/engine/ReportAssembler.java` | Task 0 | Converts final per-branch accumulators into a `MonthlyReport` with anomaly detection (fallback kit) |
| `src/main/java/edu/itc/salesreport/engine/RunningTotals.java` | Task 1 | Shared running totals interface (`add`, `rows`, `revenue`, `revenueByCategory`) |
| `src/main/java/edu/itc/salesreport/engine/UnsafeRunningTotals.java` | Task 1 | Intentionally unsynchronized `RunningTotals` demonstrating lost updates |
| `src/main/java/edu/itc/salesreport/engine/LostUpdateExperiment.java` | Task 1–3 | Multi-threaded harness comparing `unsafe`, `sync`, and `atomic` totals against a 1-thread baseline |
| `lab05/lost-update.md` | Task 1 | Lost-update experiment measurements, interleaving timeline, and explanation |
| `src/main/java/edu/itc/salesreport/engine/SynchronizedRunningTotals.java` | Task 2 | `RunningTotals` guarded by `synchronized (this)` |
| `src/test/java/edu/itc/salesreport/engine/RunningTotalsTest.java` | Task 2–3 | 50-run concurrency stress tests for `SynchronizedRunningTotals` and `AtomicRunningTotals` |
| `lab05/fixes.md` | Task 2–3 | Notes on wrong lock / `volatile`, `ConcurrentHashMap` check-then-act race, and `TotalsTiming` results |
| `src/main/java/edu/itc/salesreport/engine/AtomicRunningTotals.java` | Task 3 | Lock-free `RunningTotals` using `LongAdder`, `AtomicReference`, and `ConcurrentHashMap.merge` |
| `src/main/java/edu/itc/salesreport/engine/TotalsTiming.java` | Task 3 | Microbenchmark comparing `sync` vs. `atomic` across 1, 2, 4, and 8 threads |
| `src/main/java/edu/itc/salesreport/engine/ReportEngine.java` | Task 4 | Report engine interface (Lab-04 fallback kit) |
| `src/main/java/edu/itc/salesreport/engine/SequentialReportEngine.java` | Task 4 | Single-threaded reference report engine (Lab-04 fallback kit) |
| `src/main/java/edu/itc/salesreport/engine/PoolReportEngine.java` | Task 4 | Thread-pool report engine with thread-confined accumulators (Lab-04 fallback kit) |
| `src/main/java/edu/itc/salesreport/engine/SharedBranchTotals.java` | Task 4 | Synchronized wrapper around `BranchAccumulator` |
| `src/main/java/edu/itc/salesreport/engine/SharedTotalsReportEngine.java` | Task 4 | Shared-totals engine coordinated with `CountDownLatch` and bounded by `Semaphore` |
| `src/test/java/edu/itc/salesreport/engine/SharedTotalsReportEngineTest.java` | Task 4 | 50-run stress test comparing `SharedTotalsReportEngine` and `PoolReportEngine` against sequential output |
| `src/main/java/edu/itc/salesreport/engine/EngineTiming.java` | Task 4 | Benchmark comparing `SequentialReportEngine`, `PoolReportEngine`, and `SharedTotalsReportEngine` |
| `lab05/engine.md` | Task 4 | Unsynchronized failure proof, `EngineTiming` results, and sharing vs. no-sharing discussion |
| `src/main/java/edu/itc/salesreport/engine/BranchLedger.java` | Task 5 | Thread-safe branch revenue ledger guarded by `this` |
| `src/main/java/edu/itc/salesreport/engine/RevenueCorrections.java` | Task 5 | Broken (`moveBroken`) and globally ordered (`move`) two-ledger revenue transfer |
| `src/main/java/edu/itc/salesreport/engine/DeadlockDemo.java` | Task 5 | Two-clerk demo reproducing and verifying the fix for the opposite-direction deadlock |
| `src/test/java/edu/itc/salesreport/engine/RevenueCorrectionsTest.java` | Task 5 | Preemptive-timeout test verifying opposite moves finish without deadlocking and preserve total sum |
| `lab05/deadlock-dump.txt` | Task 5 | Raw `jcmd <pid> Thread.print` dump showing the Java-level deadlock |
| `lab05/deadlock.md` | Task 5 | Deadlock excerpt, per-thread lock/waiter/state/line analysis, and fix verification |
| `lab05/guarded-by.md` | Task 5 | Inventory of every shared mutable field in Lab 05 and its synchronization guard |
| `lab05/README.md` | Task 5 | Summary of Lab 05 files, reused inputs, and change log |

## Reused Earlier-Lab Inputs

- **Lab 02 / Lab 03 (`lab-02-final` / branch `lab-03`, commit `33587c4`):** `SalesDataGenerator`, `CsvTransactionParser`, `InvalidRowException`, `TransactionParser`, `SaleTransaction`, `BranchSummary`, `ProductTotal`, `PaymentMethod`, and `pom.xml`.
- **Fallback kit (Lab 04 / Lab 05 setup kit):** `MonthlyReport`, `BranchAccumulator`, `MonthFiles`, `ReportAssembler`, `ReportEngine`, `SequentialReportEngine`, and `PoolReportEngine`.

## Change Log

| Date | Who | What |
|------|-----|------|
| 2026-12-10 | Chum Kimchhun | Completed Lab 05 Tasks 0 & 1: fallback kit setup, `RunningTotals`, `UnsafeRunningTotals`, `LostUpdateExperiment`, and `lab05/lost-update.md` (`4c3a823`) |
| 2026-12-10 | Eang Mengly | Completed Lab 05 Tasks 2 & 3: `SynchronizedRunningTotals`, `AtomicRunningTotals`, `RunningTotalsTest`, `TotalsTiming`, and `lab05/fixes.md` (`b88c5a9`, `2d624f7`) |
| 2026-12-10 | Chheng Kimter | Completed Lab 05 Task 4 (`SharedBranchTotals`, `SharedTotalsReportEngine`, `SharedTotalsReportEngineTest`, `EngineTiming`, `lab05/engine.md`, commit `37d4d08`) and Task 5 (`BranchLedger`, `RevenueCorrections`, `DeadlockDemo`, `RevenueCorrectionsTest`, `lab05/deadlock-dump.txt`, `lab05/deadlock.md`, `lab05/guarded-by.md`, `lab05/README.md`) |
