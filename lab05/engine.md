# Lab 05 · Task 4: `SharedTotalsReportEngine`

## Proving the Test Can Fail (without `synchronized` on `SharedBranchTotals.add`)

Removing `synchronized` from `SharedBranchTotals.add(SaleTransaction)` and running `mvn -q test` fails immediately on run 1 due to lost updates across concurrent file tasks:

```text
[ERROR] Tests run: 2, Failures: 1, Errors: 0, Skipped: 0, Time elapsed: 0.902 s <<< FAILURE! -- in edu.itc.salesreport.engine.SharedTotalsReportEngineTest
[ERROR] edu.itc.salesreport.engine.SharedTotalsReportEngineTest.fiftyRunsEqualTheSequentialReport -- Time elapsed: 0.114 s <<< FAILURE!
org.opentest4j.AssertionFailedError: branches, run 1 ==> expected: <[BranchSummary[branch=BTB, revenue=64742.80, discounts=472.00, receipts=3678, revenueByCategory={Beverages=3017.60, Electronics=26016.90, Grocery=10966.60, Household=8399.50, Personal Care=12910.10, Stationery=3432.10}, ...]]
but was: <[BranchSummary[branch=BTB, revenue=50690.80, discounts=362.00, receipts=3253, revenueByCategory={Beverages=2658.20, Electronics=22557.60, Grocery=9767.70, Household=7446.40, Personal Care=11281.80, Stationery=3031.20}, ...]]
```

Restoring `synchronized` on `add` makes all 50 runs match `SequentialReportEngine` with 0 failures.

## Engine Timing (`EngineTiming 2000 8`)

- **CPU:** AMD Ryzen 9 8945HS w/ Radeon 780M Graphics (8 cores / 16 logical processors, `cores=16`)
- **Workload:** `rows=180000` (90 files × 2000 rows/file), `threads=8`, 1 warm-up run + 5 measured runs (median reported)
- **Peak open files (`SharedTotalsReportEngine`):** `4` (capped by `Semaphore(4)`)

| Engine | Median (ms) | Runs (ms) | Same as Sequential |
|--------|-------------|-----------|--------------------|
| `SequentialReportEngine` | 209 | `[194, 195, 209, 215, 217]` | `true` |
| `PoolReportEngine` | 51 | `[47, 49, 51, 52, 80]` | `true` |
| `SharedTotalsReportEngine` | 102 | `[93, 98, 102, 103, 111]` | `true` |

## Sharing vs. No Sharing

`PoolReportEngine` is faster (`51 ms` vs. `102 ms`) because each worker thread accumulates into its own thread-confined `BranchAccumulator` with zero locking, and only performs a small, one-time merge on the main thread after all tasks finish. In contrast, `SharedTotalsReportEngine` forces up to 8 worker threads to contend for the `synchronized` lock on only three shared `SharedBranchTotals` instances on every single row (plus throttling file reads to 4 at a time via `Semaphore(4)`), which serializes updates and adds monitor-acquisition overhead. You would still choose a shared, locked total when you need live, incrementally updated totals while work is still in progress (for example, a real-time dashboard or running balance), or when the per-branch state is too large in memory to duplicate across every worker thread or task.
