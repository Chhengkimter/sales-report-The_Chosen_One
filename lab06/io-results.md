# Lab 06 — Task 2: Waiting Work (Platform Pool vs Virtual Threads)

## Measurement Method
- Each configuration (`pool-4`, `pool-16`, `pool-64`, `pool-256`, `virtual`) ran in its own fresh JVM.
- Each run performed **1 warm-up** run (run 0, discarded) followed by **5 measured** runs; the reported wall time is the **median** of the 5 measured runs.
- Latency was measured from task submission (`System.nanoTime()` before `executor.submit`) inside each task, and every task returned its own `PageResult` with no shared mutable state.
- Every run checked total revenue against `SequentialReportEngine`; all 5 configurations completed with no `AssertionError`.
- The full set of 5 configurations was executed **twice** (Set 1 and Set 2) to check repeatability.
- Because the OneDrive-backed `data/` placeholders were unavailable while OneDrive was paused, the benchmark ran against `data-local/` generated deterministically with `SalesDataGenerator 2026-09 5000 data-local` (same seed `42L`, 90 files, 900 pages of 500 rows).

## Hardware & Environment
- **CPU:** AMD Ryzen 9 8945HS w/ Radeon 780M Graphics
- **Physical cores:** 8
- **Logical CPUs:** 16
- **RAM:** 15.3 GB
- **OS:** Microsoft Windows 11 Pro (10.0.26300)
- **JDK:** Oracle Java 25 (`25+37-LTS-3491`, HotSpot 64-Bit Server VM, default JVM settings)

## Results

### Set 1
| Mode | Pages | Median (ms) | Throughput (pages/s) | Latency p50 (ms) | Latency p95 (ms) | CPU (%) |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| `pool-4` | 900 | 4828 | 186 | 2418 | 4589 | 1.4 |
| `pool-16` | 900 | 1224 | 735 | 618 | 1160 | 5.5 |
| `pool-64` | 900 | 329 | 2736 | 167 | 310 | 22.7 |
| `pool-256` | 900 | 148 | 6081 | 70 | 237 | 52.6 |
| `virtual` | 900 | 146 | 6164 | 77 | 148 | 45.0 |

### Set 2
| Mode | Pages | Median (ms) | Throughput (pages/s) | Latency p50 (ms) | Latency p95 (ms) | CPU (%) |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| `pool-4` | 900 | 4829 | 186 | 2417 | 4587 | 1.4 |
| `pool-16` | 900 | 1228 | 733 | 627 | 1172 | 5.5 |
| `pool-64` | 900 | 332 | 2711 | 168 | 312 | 23.9 |
| `pool-256` | 900 | 136 | 6618 | 65 | 169 | 54.3 |
| `virtual` | 900 | 115 | 7826 | 65 | 176 | 53.8 |

The two sets agree very closely for `pool-4`, `pool-16`, and `pool-64`. At the short wall times of `pool-256` (148 vs 136 ms) and `virtual` (146 vs 115 ms), normal OS scheduling and GC jitter account for the larger percentage difference, and `virtual` is the fastest in both sets.

## Throughput Chart (Set 2, thousands of pages/s)

```mermaid
xychart-beta
    title "Waiting work: throughput (1,000 pages/s) - Set 2"
    x-axis ["pool-4", "pool-16", "pool-64", "pool-256", "virtual"]
    y-axis "1,000 pages/s" 0 --> 9
    bar [0.19, 0.73, 2.71, 6.62, 7.83]
```

## Pool-4 Arithmetic Check
- Total pages: **900**
- Pages per thread in `pool-4`: `900 / 4 = 225` pages per thread.
- Set 1 median: `4,828 ms` (Set 2: `4,829 ms`).
- Average time a thread is held per page:
  - `W = 4,828 ms / 225 = 21.46 ms` (`0.02146 s`) per page (Set 2: `4,829 / 225 = 21.46 ms`).
- Maximum theoretical throughput for 4 threads:
  - `4 / W = 4 / 0.02146 s ≈ 186.4 pages/s`, which matches the measured **186 pages/s**.
- **Why is W slightly more than 20 ms?**
  Each page sleeps/waits for 20 ms in `SlowStorage`, and the extra ~1.46 ms per page comes from parsing the 500 CSV rows and summing them into `BranchTotals`, plus OS timer granularity/wake-up delay and task scheduling overhead.

## Questions

### 1. Why is the CPU utilisation so low for `pool-4`?
With only 4 platform threads, each thread spends ~20 ms blocked waiting on `SlowStorage` for every ~1.46 ms of actual CPU work (parsing and summing). So even those 4 threads are busy less than 7 % of the time. Averaged across all **16 logical CPUs**, 4 mostly idle threads keep total CPU utilisation at only **1.4 %**. The remaining 12 logical CPUs sit completely idle because there are no runnable tasks for them.

### 2. Why does `virtual` need far fewer platform threads than `pool-256` to be faster?
In `pool-256`, every blocked page holds onto its own OS/platform thread while waiting the 20 ms. The JVM and OS must allocate 256 thread stacks (MBs of memory) and schedule/context-switch between 256 platform threads, yet only 256 of the 900 pages can wait concurrently at any instant.

With virtual threads (`Executors.newVirtualThreadPerTaskExecutor()`), all **900 pages** can start and wait concurrently. Whenever a virtual thread hits the blocking wait in `SlowStorage`, the JVM **unmounts** it from its carrier platform thread and frees that carrier to run another virtual thread. As a result, `virtual` only needs about as many carrier platform threads as there are logical CPUs (16 on this machine) instead of 256, avoiding OS thread overhead while achieving higher concurrency and lower wall time (115 ms vs 136 ms in Set 2; 146 ms vs 148 ms in Set 1).
