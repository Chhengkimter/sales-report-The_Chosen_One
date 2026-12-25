# Lab 06 — Task 3: Computing Work (Pool Size Benchmark)

## Measurement Method
- Each configuration (`pool-1`, `pool-2`, `pool-4`, `pool-8`, `pool-16`, `pool-32`, `pool-128`, `virtual`) was measured by `CpuBenchmark.measure(...)` with **1 warm-up** run (run 0, discarded) followed by **5 measured** runs; the reported wall time is the **median** of the 5 measured runs.
- Every report was verified against `SequentialReportEngine` with `ReportCheck.requireSameTotals(expected, report)`.
- The full benchmark suite was executed **twice** (Set 1 and Set 2), each in a fresh JVM, against `data-big` (generated deterministically with `SalesDataGenerator 2026-09 50000 data-big`: 90 files, 50,000 rows/day, 4.5 million rows total).

## Hardware & Environment
- **CPU:** AMD Ryzen 9 8945HS w/ Radeon 780M Graphics
- **Physical cores:** 8
- **Logical CPUs:** 16
- **RAM:** 15.3 GB
- **OS:** Microsoft Windows 11 Pro (10.0.26300)
- **JDK:** Oracle Java 25 (`25+37-LTS-3491`, HotSpot 64-Bit Server VM, default JVM settings)

## Results

### Set 1
| Engine | Median (ms) | Speed-up | CPU (%) |
| --- | ---: | ---: | ---: |
| `pool-1` | 7538 | 1.00x | 9.6 |
| `pool-2` | 4083 | 1.85x | 17.6 |
| `pool-4` | 2334 | 3.23x | 29.3 |
| `pool-8` | 1605 | 4.70x | 48.5 |
| `pool-16` | 1457 | 5.17x | 60.3 |
| `pool-32` | 1517 | 4.97x | 60.8 |
| `pool-128` | 1558 | 4.84x | 61.8 |
| `virtual` | 1435 | 5.25x | 62.2 |

### Set 2
| Engine | Median (ms) | Speed-up | CPU (%) |
| --- | ---: | ---: | ---: |
| `pool-1` | 7929 | 1.00x | 9.6 |
| `pool-2` | 4343 | 1.83x | 17.2 |
| `pool-4` | 2431 | 3.26x | 29.9 |
| `pool-8` | 1832 | 4.33x | 49.6 |
| `pool-16` | 1530 | 5.18x | 60.4 |
| `pool-32` | 1466 | 5.41x | 59.3 |
| `pool-128` | 1647 | 4.81x | 56.2 |
| `virtual` | 1290 | 6.15x | 66.6 |

## Speed-up Chart (Set 1 vs Ideal Speed-up)

```mermaid
xychart-beta
    title "Computing work: measured speed-up vs ideal (8 physical cores) - Set 1"
    x-axis ["pool-1", "pool-2", "pool-4", "pool-8", "pool-16", "pool-32", "pool-128", "virtual"]
    y-axis "Speed-up (x)" 0 --> 9
    bar [1.00, 1.85, 3.23, 4.70, 5.17, 4.97, 4.84, 5.25]
    line [1, 2, 4, 8, 8, 8, 8, 8]
```

## Answers

### (a) From which pool size does the speed-up stop growing?
Speed-up grows quickly up to **`pool-8`** (4.70x in Set 1, 4.33x in Set 2) and gets its last modest gain at **`pool-16`** (5.17x in Set 1, 5.18x in Set 2, matching the 16 logical CPUs via SMT/hyper-threading). Beyond `pool-16`, adding more platform threads stops helping: `pool-32` (4.97x / 5.41x) is within noise of `pool-16`, and `pool-128` (4.84x / 4.81x) is slightly **slower** in both sets because of extra scheduling and context-switching overhead.

### (b) Why is it far below the ideal (8x), even though the CPU is 50–60 % busy?
Three main factors cap the speed-up at ~5.2x instead of the ideal 8x:
1. **Parallel garbage collection overhead:** Even `pool-1` uses **9.6 %** of 16 logical CPUs (~1.54 CPUs), not `1/16 = 6.25 %`. The JVM's GC threads run alongside the worker threads, allocating/collecting millions of CSV line strings and parsed objects. With more worker threads, allocation rate rises and GC consumes more CPU and triggers stop-the-world pauses.
2. **Shared memory bandwidth and cache contention:** All threads read CSV files from the OS page cache and write intermediate objects to the same heap through shared L3 cache and RAM channels. Beyond a certain number of active cores, threads stall waiting on memory instead of doing useful arithmetic.
3. **Serial parts of the run (Amdahl's law):** Listing files, creating/closing the executor, gathering futures, and merging the per-branch/per-day results into the final `MonthlyReport` run sequentially. Those non-parallel fractions put a hard upper bound on achievable speed-up.

### (c) Do virtual threads help here? Why or why not?
For **pure CPU-bound work**, virtual threads do not fundamentally give more compute power because they still execute on the same carrier platform threads (up to the 16 logical CPUs). However, in our measurements `virtual` actually ran slightly faster than `pool-16` (1435 ms / 5.25x in Set 1, 1290 ms / 6.15x in Set 2) and reached 62–67 % CPU utilisation. That small advantage comes from the `ForkJoinPool` scheduler behind virtual threads doing work-stealing across the 90 file tasks and avoiding any fixed-pool queue/thread overhead, rather than from unmounting on I/O (since the files are already in OS memory).

## Chosen Pool Size
For computing work on our machine we choose a pool of **16 threads** (equal to the number of logical CPUs), because it reaches essentially the peak speed-up (~5.17x–5.18x, ~1.46–1.53 s) consistently in both sets without the extra memory and scheduling overhead of `pool-32` or `pool-128`.
