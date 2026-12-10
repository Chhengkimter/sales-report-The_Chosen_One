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


---

# Lab 05 · Task 3 Fixes (`AtomicRunningTotals` & Timing)

## Step 2: `ConcurrentHashMap` with `getOrDefault` + `put`

- **Command:** `java -cp target/classes edu.itc.salesreport.engine.LostUpdateExperiment atomic 20 8 50`
- **Result:** `20 wrong, 0 hangs, lowest rows 4500 of 4500` (`baseline: rows=4500 revenue=32010.50`)
- **Sample run comparison:**
  - `run rows=4500 revenue=32010.50` (both match the baseline)
  - `byCategory={Beverages=1369.80, Electronics=10422.80, Grocery=5230.70, Household=4290.80, Personal Care=6386.20, Stationery=1567.20}`
  - `expected  ={Beverages=1506.70, Electronics=12229.20, Grocery=5509.50, Household=4527.70, Personal Care=6594.50, Stationery=1642.90}`
- **What is wrong and why:** `rows` and `revenue` are right because `LongAdder.increment()` and `AtomicReference.accumulateAndGet(...)` are each thread-safe, but `revenueByCategory()` is lower than expected for every category. Even though `ConcurrentHashMap` makes `getOrDefault` and `put` individually thread-safe, executing them as two separate calls still creates a check-then-act race: two threads can read the same `old` value for a category, add their own `r`, and overwrite each other's `put`, losing updates. Replacing those two calls with one atomic `byCategory.merge(t.category(), r, BigDecimal::add)` call fixes the race (`0 wrong`).

## Step 5–6: `TotalsTiming 2000` Results

- **CPU:** AMD Ryzen 7 6800H with Radeon Graphics (8 cores / 16 logical processors, `cores=16`)
- **Workload:** `rows=180000` (`rowsPerFile=2000`), 1 warm-up run + 5 measured runs per row

| impl   | threads | median ms | all runs             |
|--------|---------|-----------|----------------------|
| sync   | 1       | 10        | [9, 10, 10, 10, 13]  |
| sync   | 2       | 23        | [22, 23, 23, 24, 30] |
| sync   | 4       | 23        | [22, 23, 23, 23, 24] |
| sync   | 8       | 24        | [24, 24, 24, 25, 25] |
| atomic | 1       | 10        | [10, 10, 10, 11, 15] |
| atomic | 2       | 17        | [16, 16, 17, 17, 17] |
| atomic | 4       | 20        | [19, 20, 20, 20, 20] |
| atomic | 8       | 29        | [24, 25, 29, 30, 31] |

- **Do more threads make these totals faster? Why or why not?**
  No — 1 thread is the fastest (`10 ms` median for both `sync` and `atomic`), and adding more threads makes both implementations slower (`23–24 ms` for `sync`, `17–29 ms` for `atomic`). Because every transaction updates the exact same shared totals object (`this` lock in `sync`, or `AtomicReference<BigDecimal>` and the 6 category keys in `atomic`), threads experience heavy **contention**: they spend most of their time either blocked waiting for the `synchronized` monitor or spinning and retrying failed compare-and-swap (CAS) operations on `revenue` and the shared category entries, plus cache-line ping-ponging across cores.
