# ADR-006: Multitasking model for the monthly report system

- Status: proposed
- Date: 2026-12-29
- Deciders: CHHENG KIMTER, CHUM KIMCHHUN, EANG MENGLY, SAO DALI INACO
- Reviewed by: <names of the other pair>

## Context
Angkor Mart's monthly sales report aggregates 90 daily CSV files across `PNH`, `REP`, and `BTB` (~1.8M rows in `data-big`, chain revenue `16319000.54`). Every multitasking model must produce the exact same totals as `SequentialReportEngine`, measured on our lab machines (`lab06/observations.md`: i5-11400H, 12 logical CPUs; `lab06/cpu-results.md`: Ryzen 9 8945HS, 16 logical CPUs; `lab06/comparison.md`: i9-13900KS, 32 logical CPUs, Windows 11, JDK 25). The PDF library is native code and crashed twice last month, so fault isolation matters as much as raw speed for native and external work.

## Decision
| Part of the work | Model | Evidence (file: number) |
| :--- | :--- | :--- |
| Download day files from branches | Virtual threads | `lab06/observations.md`: lower working set in virtual mode (`4060 MB` vs `5595 MB` pool); `lab06/comparison.md`: `184 ms` / `5.04x`–`5.10x` on `data-big` with `ReportCheck` passing |
| Parse and add up the rows | Platform thread pool (sized to logical CPUs) | `lab06/cpu-results.md`: speed-up peaks at `pool-16` (`5.17x` / `5.18x`, `1457–1530 ms`) and plateaus/regresses at `pool-128` (`4.84x` / `4.81x`); `lab06/comparison.md`: `pool-32` hits `179–189 ms` (`4.90x`–`5.24x`) |
| Render the PDF (native library) | Separate worker process (`ProcessBuilder`) | `lab06/process-run.md`: `WORKER_FAIL=PNH` (`exit code 1`) left `REP` (`1357597.86`) and `BTB` (`1359435.98`) healthy, and `WORKER_HANG=REP` was killed after `10 s` with zero orphan JVMs in `jcmd -l` |
| Report viewer UI (Lab-03) | JavaFX UI thread + background tasks | `lab06/observations.md`: CPU-bound parsing used `71–74%` CPU (`178921–184000 ms` CPU time), so keeping it off the UI thread prevents freezing while avoiding extra JVM startup cost |
| Run an analyst's Python script | Separate OS process (`ProcessBuilder` + timeout) | `lab06/comparison.md`: `process` isolates crashes/hangs at the OS boundary (`0.0%`–`0.1%` parent CPU in `CpuMeter`) rather than risking the main JVM |

```mermaid
flowchart LR
  C[Coordinator JVM<br>ProcessReportEngine] --> W1[PNH worker JVM]
  C --> W2[REP worker JVM]
  C --> W3[BTB worker JVM]
  W1 --> F1[download files:<br>virtual threads]
  W1 --> P1[parse and add up:<br>platform pool]
  C --> R[renderer JVM<br>native PDF library]
  W1 -. SUMMARY line .-> C
  W2 -. SUMMARY line .-> C
  W3 -. SUMMARY line .-> C
```

## Consequences
Good:
- Native PDF crashes, Python script errors, or branch hangs are isolated to their own OS process and cleaned up with timeouts and `destroyForcibly()`.
- I/O-heavy downloads scale cleanly with virtual threads, while CPU-bound CSV parsing stays near peak speed-up on a core-sized platform pool.

Bad (the price we accept):
- Process boundaries add cold-start and IPC overhead (`600–603 ms` / `1.54x`–`1.56x` vs `179–189 ms` for `pool-32` in `lab06/comparison.md`) and duplicate JVM memory per worker.
- `SummaryLine` only carries core totals and category revenues, so additional fields require extending the IPC format (e.g., JSON in Lab-07).

## Alternatives we rejected
1. **Single JVM with a huge platform thread pool (`pool-128+`) for everything:** rejected because `lab06/cpu-results.md` shows no gain beyond `pool-16` (`4.84x` / `4.81x` vs `5.17x` / `5.18x`) and it offers zero isolation against native PDF crashes or `System.exit(1)`.
2. **One worker process per branch for all CSV parsing with a single thread inside each worker:** rejected because cold JVM startup and single-threaded branch execution only reached `1.54x`–`1.56x` (`600–603 ms`) in `lab06/comparison.md`, compared to `4.90x`–`5.24x` (`179–189 ms`) with `pool-32`.