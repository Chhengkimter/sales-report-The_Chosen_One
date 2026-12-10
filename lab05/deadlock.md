# Lab 05 · Task 5: Deadlock Analysis

## Thread Dump Excerpt (`lab05/deadlock-dump.txt`)

Captured with `jcmd 22720 Thread.print > lab05/deadlock-dump.txt` while running `DeadlockDemo broken`:

```text
Found one Java-level deadlock:
=============================
"clerk-PNH-to-REP":
  waiting to lock monitor 0x0000017e7da4ba30 (object 0x000000071a748d20, a edu.itc.salesreport.engine.BranchLedger),
  which is held by "clerk-REP-to-PNH"

"clerk-REP-to-PNH":
  waiting to lock monitor 0x0000017e7da4b620 (object 0x000000071a821e28, a edu.itc.salesreport.engine.BranchLedger),
  which is held by "clerk-PNH-to-REP"

Java stack information for the threads listed above:
===================================================
"clerk-PNH-to-REP":
	at edu.itc.salesreport.engine.RevenueCorrections.moveBroken(RevenueCorrections.java:14)
	- waiting to lock <0x000000071a748d20> (a edu.itc.salesreport.engine.BranchLedger)
	- locked <0x000000071a821e28> (a edu.itc.salesreport.engine.BranchLedger)
	at edu.itc.salesreport.engine.DeadlockDemo.lambda$main$0(DeadlockDemo.java:19)
	at edu.itc.salesreport.engine.DeadlockDemo$$Lambda/0x0000000029040428.run(Unknown Source)
	at java.lang.Thread.runWith(java.base@25/Thread.java:1487)
	at java.lang.Thread.run(java.base@25/Thread.java:1474)
"clerk-REP-to-PNH":
	at edu.itc.salesreport.engine.RevenueCorrections.moveBroken(RevenueCorrections.java:14)
	- waiting to lock <0x000000071a821e28> (a edu.itc.salesreport.engine.BranchLedger)
	- locked <0x000000071a748d20> (a edu.itc.salesreport.engine.BranchLedger)
	at edu.itc.salesreport.engine.DeadlockDemo.lambda$main$1(DeadlockDemo.java:29)
	at edu.itc.salesreport.engine.DeadlockDemo$$Lambda/0x0000000029041800.run(Unknown Source)
	at java.lang.Thread.runWith(java.base@25/Thread.java:1487)
	at java.lang.Thread.run(java.base@25/Thread.java:1474)

Found 1 deadlock.
```

## Clerk Thread Breakdown

| Thread | State | Lock Held | Lock Waited For | Source Line |
|--------|-------|-----------|-----------------|-------------|
| `clerk-PNH-to-REP` | `BLOCKED (on object monitor)` | `<0x000000071a821e28>` (`BranchLedger` for `PNH`) | `<0x000000071a748d20>` (`BranchLedger` for `REP`, held by `clerk-REP-to-PNH`) | `RevenueCorrections.java:14` (called from `DeadlockDemo.java:19`) |
| `clerk-REP-to-PNH` | `BLOCKED (on object monitor)` | `<0x000000071a748d20>` (`BranchLedger` for `REP`) | `<0x000000071a821e28>` (`BranchLedger` for `PNH`, held by `clerk-PNH-to-REP`) | `RevenueCorrections.java:14` (called from `DeadlockDemo.java:29`) |

## Fix Verification

`RevenueCorrections.move` enforces a single global lock order by locking the ledger with the alphabetically smaller `branch()` code first (`"PNH"` before `"REP"` via `compareTo`), eliminating circular wait:

```text
$ java -cp target/classes edu.itc.salesreport.engine.DeadlockDemo fixed
pid 34640, mode fixed
done: PNH 1000.00, REP 1000.00, sum 2000.00
```
