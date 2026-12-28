# Lab 06 - Task 5: Model Comparison

## Measurement Method & Hardware

- **Method:** Each model ran in the same `ModelComparison` harness against `data-big` (`2026-09`, 90 CSV files, 20,000 rows/branch/day, ~1.8M rows), with 1 warm-up run followed by 5 measured runs; reported times are the median of the 5 measured runs, verified against `SequentialReportEngine` via `ReportCheck.requireSameTotals`.
- **Hardware & Environment:** 13th Gen Intel Core i9-13900KS (32 logical CPUs reported by `availableProcessors()`), 32 GB RAM, Windows 11, JDK 25, Apache Maven.
- **Note on teammates' prior `lab06/` files:** `observations.md` records an i5-11400H (12 logical CPUs) and `cpu-results.md` records a Ryzen 9 8945HS (16 logical CPUs) from earlier runs; the two runs below were measured directly on this machine (`pool-32`).

## Run 1 (`data-big`)

| Model | Median (ms) | Speed-up | CPU (%) | Peak Threads (parent JVM) |
| :--- | ---: | ---: | ---: | ---: |
| `sequential` | 927 | 1.00x | 5.0 | 7 |
| `pool-32` | 189 | 4.90x | 66.4 | 39 |
| `virtual` | 184 | 5.04x | 61.2 | 40 |
| `process` | 603 | 1.54x | 0.0 | 40 |

## Run 2 (`data-big`)

| Model | Median (ms) | Speed-up | CPU (%) | Peak Threads (parent JVM) |
| :--- | ---: | ---: | ---: | ---: |
| `sequential` | 938 | 1.00x | 5.9 | 7 |
| `pool-32` | 179 | 5.24x | 61.4 | 39 |
| `virtual` | 184 | 5.10x | 60.2 | 40 |
| `process` | 600 | 1.56x | 0.1 | 40 |

## Crash in One Branch

| Model | Effect of a Crash in One Branch |
| :--- | :--- |
| `sequential` | An uncaught exception aborts the entire report run; calling `System.exit(1)` kills the whole JVM. |
| `pool-32` | A task exception fails `Future.get()` and aborts the report; `System.exit(1)` in any worker thread kills all branches. |
| `virtual` | Same as `pool-32`: shared heap and JVM process, so a task failure fails the report and `System.exit(1)` kills everything. |
| `process` | Contained to the failing child JVM (`exit code 1`); as verified in `lab06/process-run.md` (`WORKER_FAIL=PNH`), `REP` and `BTB` still finish with valid totals. |

## Explaining the Two Surprising Numbers

1. **Why `process` shows ~0% CPU (`0.0%` / `0.1%`):** `CpuMeter` reads `OperatingSystemMXBean.getProcessCpuTime()` for the **parent coordinator JVM** only. Because `ProcessReportEngine` delegates the CSV parsing and aggregation to three separate child JVMs, the parent itself mostly spawns processes, reads stdout pipes, and waits—so almost all CPU time happens outside the parent's `CpuMeter`.
2. **Why `process` is slower than `pool-32` and `virtual`:** Each `WorkerMain` invocation starts a fresh, cold JVM (paying classloading/JIT warm-up and process-spawn overhead) and processes its branch with a single-threaded loop instead of spreading all 90 files across 32 threads in one warm JVM, plus `SummaryLine` formatting/parsing over pipes adds IPC overhead.