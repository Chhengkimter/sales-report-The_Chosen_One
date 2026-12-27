# Lab 06 - Task 1: Processes and Threads

## Hardware & Environment

- **CPU:** 11th Gen Intel(R) Core(TM) i5-11400H @ 2.70GHz
- **Physical cores:** 6
- **Logical CPUs:** 12
- **RAM:** 24 GB
- **OS:** Windows 11
- **JDK:** Oracle Java 25 (25+37-LTS-3491, HotSpot 64-Bit Server VM)
- **Maven:** 3.10.0

## Measurement Method

- Program: `ObserveRun pool|virtual <seconds> data-big` (90 files, 20,000 rows per branch per day). Every run printed the expected chain revenue, 16319000.54.
- Thread dumps: `jcmd <pid> Thread.print`, saved in `thread-dump.txt` (pool) and `thread-dump-virtual.txt` (virtual).
- OS threads and memory: PowerShell `Get-Process` during a run. Memory is the working set.
- CPU %: CPU time used by the process over 10 seconds, divided by 10 s x 12 logical CPUs (100 % = all 12 busy).
- CPU time and wall time: one 20-second run per mode, wall time from `time`.
- The values come from several runs of the program, so they are not all from the same process.

## Results

| View (during a run, big data set)      | Pool mode | Virtual mode |
| -------------------------------------- | --------: | -----------: |
| Java threads after a run (usual value) |        19 |           20 |
| Java threads, peak                     |        19 |           20 |
| `jcmd Thread.print` entries            |        41 |           40 |
| OS threads                             |        43 |           46 |
| Memory (MB)                            |      5595 |         4060 |
| CPU %                                  |        71 |           74 |
| CPU time used (ms)                     |    178921 |       184000 |
| Wall time (ms)                         |     20328 |        20712 |
| CPU time / wall time                   |       8.8 |          8.9 |

### Threads in the dumps, by kind

| Kind                                                 | Pool mode | Virtual mode |
| ---------------------------------------------------- | --------: | -----------: |
| `pool-...-thread-...` (our pool)                     |        12 |            0 |
| `ForkJoinPool-...` (carriers of the virtual threads) |         0 |           12 |
| `GC Thread#...` (garbage collector)                  |        10 |           10 |
| `C1` / `C2 CompilerThread...` (JIT compiler)         |         2 |            2 |
| Others (`main` and JVM helper threads)               |        17 |           16 |
| **Total**                                            |    **41** |       **40** |

### Notes

- After a pool run we usually see 19 Java threads, not 7 as in the lab's example. Our `PoolReportEngine` calls `shutdown()` and returns without waiting, so the 12 pool threads are often still ending when they are counted (12 + 7 = 19). In some runs part of them had already ended, and we saw values as low as 8.
- In virtual mode the count stays at 20, because the 12 carrier threads stay alive between runs.
- `Thread.print` lists platform threads only, so the virtual threads themselves are not in `thread-dump-virtual.txt`.

## Questions

**(a) Why does the OS show more threads than "java threads"?**

The OS counts every thread in the process: 43. "Java threads" was 19. The JVM also starts its own threads, including 10 GC threads (clean up memory) and 2 JIT compiler threads (turn bytecode into fast machine code), and "java threads" doesn't count those.

**(b) Which threads are yours?**

Pool mode: the 12 pool- threads, plus main, which runs your code. Virtual mode: your tasks run in virtual threads, which Thread.print doesn't show. The 12 ForkJoinPool carriers belong to the JVM and run them.

**(c) Why is "CPU time used" much larger than the wall time of the run?**

CPU time adds up the work of all threads. About 8.8 CPUs were busy at once, so 20 seconds on the clock became about 179 seconds of CPU time. That includes the GC and JIT threads too.
