# Lab 05 · Task 2 Fixes

## Experiment 1: Wrong Lock (`synchronized (new Object())`)

- **Command:** `java -cp target/classes edu.itc.salesreport.engine.LostUpdateExperiment sync 20 8 50`
- **Result:** `20 wrong, 0 hangs, lowest rows 2028 of 4500` (`baseline: rows=4500 revenue=32010.50`)
- **Reason:** Every call to `add(...)` creates a brand-new `Object` instance and locks on that fresh object rather than on the shared `this` instance. Because different threads hold locks on different objects, they still enter the critical section at the same time and overwrite each other's updates to `rows`, `revenue`, and `byCategory` (and readers using `synchronized (this)` are not synchronized with writers either).

## Experiment 2: `volatile` (`rows` and `revenue`)

- **Command:** `java -cp target/classes edu.itc.salesreport.engine.LostUpdateExperiment volatile 20 8 50`
- **Result:** `20 wrong, 0 hangs, lowest rows 2953 of 4500` (`baseline: rows=4500 revenue=32010.50`)
- **Why `volatile` is not enough:** `volatile` only guarantees memory visibility across threads, not mutual exclusion or atomicity, so compound read-modify-write operations (`rows++`, `revenue = revenue.add(r)`) and check-then-act map updates still interleave and lose updates.

## Question: Why compute `t.revenue()` before the `synchronized` block?

Computing `t.revenue()` before entering `synchronized (this)` keeps the critical section as short as possible because `t` is an immutable transaction with no shared mutable state, which minimizes the time the lock is held and reduces contention among worker threads.
