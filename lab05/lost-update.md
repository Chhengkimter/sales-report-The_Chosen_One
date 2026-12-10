13th Gen Intel(R) Core(TM) i9-13900KS, 24 cores / 32 logical processors

| Threads | Rows per file | Wrong runs (out of 20) | Lowest rows seen | Expected rows |
|---------|---------------|------------------------|------------------|---------------|
| 1       | 50            | 0                      | 4500             | 4500          |
| 2       | 50            | 20                     | 3438             | 4500          |
| 8       | 50            | 20                     | 1382             | 4500          |
| 8       | 500           | 20                     | 8636             | 45000         |

## Timeline (`rows++` losing an update: 41 -> 42)

| T1 | T2 |
|----|----|
| Read `rows` -> `41` | |
| | Read `rows` -> `41` |
| Compute `41 + 1 = 42`, write `rows = 42` | |
| | Compute `41 + 1 = 42`, write `rows = 42` |

## Explanation

With a single thread, each read-modify-write and check-then-act operation runs to completion without interference from another thread, so every increment and update is preserved. With two or more threads running concurrently without synchronization, threads interleave their reads and writes and overwrite one another's updates—and more threads or more rows increase contention and overlapping accesses, losing more updates.