# ADR-006: Concurrency Model for Monthly Sales Report Generation

- **Status:** Accepted
- **Date:** 2026-12-27
- **Deciders:** The Chosen One Team (Chum Kimchhun, Chheng Kimter, Sao Dali Inaco, Eang Mengly)

## Context

Angkor Mart's monthly sales report engine aggregates CSV sales data across branches (`PNH`, `REP`, `BTB`) and computes monthly and chain-wide totals. In Lab 06, we evaluated three concurrency models:

1. **Platform Thread Pool (`ExecutorService`):** Fixed-size worker pools (`pool-1` through `pool-128`) sharing a single JVM heap, GC, and address space.
2. **Virtual Threads (Java 25):** Lightweight threads scheduled onto `ForkJoinPool` carrier threads within a single JVM.
3. **Multi-Process IPC (`ProcessReportEngine` + `WorkerMain`):** One child JVM per branch communicating over stdout `SUMMARY|...` lines and exit codes, merged by the parent process.

### Evidence Summary

- **Thread-pool vs. virtual-thread observation (`lab06/observations.md`):** On `data-big` (90 files, 20,000 rows/branch/day), both modes produced chain revenue `16319000.54` with similar wall times (`20328 ms` pool vs. `20712 ms` virtual) and CPU utilization (`71%` vs. `74%`), while virtual mode used less working-set memory (`4060 MB` vs. `5595 MB`).
- **CPU scaling (`lab06/cpu-results.md`):** Speed-up rose up to `pool-16` (`5.17x` / `5.18x`, ~`1.46–1.53 s`) and plateaued or regressed at `pool-128` due to GC pressure, cache/memory-bandwidth contention, and scheduling overhead.
- **Process isolation & fault drills (`ProcessReportEngine`):** On `data` (90 files, 5,000 rows/day), 3 branch JVMs ran concurrently and completed in `348 ms`. In `ProcessReportEngineTest`, a simulated `PNH` crash (`WORKER_FAIL=PNH`, exit code `1`) did not stop `REP` or `BTB`, and a hung `REP` worker (`WORKER_HANG=REP`) was forcibly terminated after timeout with no orphan `WorkerMain` processes left in `jcmd -l`.

## Comparison

| Dimension | Platform Thread Pool | Virtual Threads | Multi-Process IPC (`ProcessReportEngine`) |
| :--- | :--- | :--- | :--- |
| **Fault isolation** | Low (uncaught error/OOM can hit JVM) | Low (shares JVM heap & fatal faults) | **High** (per-branch JVM crash/hang is contained) |
| **Memory overhead** | Shared heap; higher working set in pool runs | Shared heap; lower working set in observed run | Highest (separate JVM + classloading per branch) |
| **IPC / merge cost** | In-memory objects (zero serialization) | In-memory objects (zero serialization) | Pipe parsing (`SummaryLine`) + exit-code checks |
| **Throughput / scaling** | Strong up to logical core count (`pool-16`) | Comparable/slightly ahead on work-stealing | Good for coarse branch-level parallelism (`348 ms` on `data`) |
| **Operational control** | Thread interrupts; harder hard-kill | Cooperative/carrier-bound | Deterministic `waitFor(timeout)` + `destroyForcibly()` |

## Decision

We adopt **Multi-Process IPC (`ProcessReportEngine`)** for **branch-level orchestration and fault-isolated batch runs** (with deterministic timeouts, `destroyForcibly()` cleanup, and branch-name sorting so `MonthlyReport` matches `SequentialReportEngine` ordering), while keeping **thread/virtual-thread pools** as an option for **in-process, high-density sub-tasks** where low memory duplication matters more than hard process isolation.

## Consequences

### Positive

- **Blast-radius containment:** A crashing (`exit=1`) or hanging (`WORKER_HANG`) branch worker fails only that branch and never corrupts sibling branch results.
- **Deterministic timeout recovery:** Parent enforces `waitFor(timeout)` and kills stuck JVMs without leaving stray `WorkerMain` processes.
- **Verifiable contract:** Line-oriented `SUMMARY|...` output plus exit codes makes workers easy to test and smoke-check independently.

### Negative

- **Higher memory & startup cost:** Spawning child JVMs repeats runtime/classloading overhead compared to a single pooled JVM.
- **Coarser summary payload:** `SummaryLine` round-trips core totals and category revenues, so fine-grained fields (`topProducts`, `revenueByPayment`) are not carried across the pipe unless extended.