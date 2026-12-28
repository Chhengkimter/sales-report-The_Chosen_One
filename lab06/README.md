# Lab-06 · Concept of Multitasking

| File | Task | Content |
| :--- | :--- | :--- |
| `observations.md` | 1 | processes and threads, hardware, thread-dump counts, answers |
| `thread-dump.txt` | 1 | output of `jcmd <pid> Thread.print` |
| `io-results.md` | 2 | waiting work (`SlowStorage`), two sets, throughput chart, pool-4 arithmetic |
| `cpu-results.md` | 3 | computing work, two tables, speed-up chart, pool-size choice |
| `process-run.md` | 4 | worker processes, exit codes, crash and hang drills, `jcmd -l` check |
| `comparison.md` | 5 | four models on `data-big`, two runs, crash row, CPU%/speed explanations |
| `adr-006-multitasking-model.md` | 5 | ADR with 5-part decision table, diagram, consequences, alternatives, peer review |
| `README.md` | 5 | Lab-06 file index, reused inputs, and change log |

## Inputs reused

| Input | From | Commit or tag |
| :--- | :--- | :--- |
| `ReportEngine`, `SequentialReportEngine`, `PoolReportEngine` | Lab-04 | `lab-06` / kit A |
| `ExecutorReportEngine`, `CpuMeter`, `Stats`, `SlowStorage`, `ReportCheck` | Lab-06 | kit B |
| `SummaryLine`, `WorkerMain`, `ProcessReportEngine`, `ModelComparison` | Lab-06 | `lab-06` (this branch) |

## Change log

| Date | Author(s) | Change |
| :--- | :--- | :--- |
| 2026-12-29 | CHHENG KIMTER, CHUM KIMCHHUN, EANG MENGLY, SAO DALI INACO | Completed Task 4 (`process-run.md`) and Task 5 (`ModelComparison.java`, `comparison.md`, `adr-006-multitasking-model.md`, `README.md`) |