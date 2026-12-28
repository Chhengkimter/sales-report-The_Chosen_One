# Lab 06 - Task 4: Worker Processes, Crash Drill, and Hang Drill

## Exit Codes

| Exit Code / Outcome | Meaning |
| :--- | :--- |
| `0` | Worker completed normally and printed one `SUMMARY\|...` line on stdout |
| `1` | Uncaught exception / simulated crash inside worker |
| `2` | Invalid or missing CLI arguments (`WorkerMain.EXIT_USAGE`) |
| `3` | No data files found for the requested branch (`WorkerMain.EXIT_NO_DATA`) |
| Timeout (`destroyForcibly()`) | Parent waited past timeout and forcibly terminated the hung child JVM |

## Manual Checks & Drills Output

```text
$ java -cp target/classes edu.itc.salesreport.ipc.WorkerMain PNH 2026-09 data; echo "exit=$?"
[worker 32824] PNH started
SUMMARY|branch=PNH|revenue=1355958.75|discounts=5566.50|receipts=50046|cat.Beverages=73179.14|cat.Electronics=468835.85|cat.Grocery=315918.19|cat.Household=190749.54|cat.Personal Care=262324.60|cat.Stationery=44951.43
[worker 32824] PNH done, 149969 rows
exit=0

$ java -cp target/classes edu.itc.salesreport.ipc.WorkerMain PNH; echo "exit=$?"
usage: WorkerMain BRANCH yyyy-MM dataDir
exit=2

$ java -cp target/classes edu.itc.salesreport.ipc.WorkerMain XYZ 2026-09 data; echo "exit=$?"
[worker 38888] XYZ started
[worker 38888] no files for XYZ
exit=3

$ java -cp target/classes edu.itc.salesreport.ipc.ProcessReportEngine data
parent pid 19528
[worker 38884] PNH started
[worker 38708] REP started
[worker 37184] BTB started
[worker 38884] PNH done, 149969 rows
[worker 37184] BTB done, 149966 rows
[worker 38708] REP done, 149970 rows
PNH pid 38884 exit 0 revenue 1355958.75
REP pid 38708 exit 0 revenue 1357597.86
BTB pid 37184 exit 0 revenue 1359435.98
3 workers finished in 347 ms

$ WORKER_FAIL=PNH java -cp target/classes edu.itc.salesreport.ipc.ProcessReportEngine data
parent pid 27900
[worker 9464] PNH started
Exception in thread "main" java.lang.IllegalStateException: simulated crash in PNH
        at edu.itc.salesreport.ipc.WorkerMain.failIfAsked(WorkerMain.java:51)
        at edu.itc.salesreport.ipc.WorkerMain.main(WorkerMain.java:32)
[worker 18296] REP started
[worker 35284] BTB started
[worker 18296] REP done, 149970 rows
[worker 35284] BTB done, 149966 rows
PNH pid 9464 FAILED: exit code 1
REP pid 18296 exit 0 revenue 1357597.86
BTB pid 35284 exit 0 revenue 1359435.98
3 workers finished in 311 ms

$ WORKER_HANG=REP java -cp target/classes edu.itc.salesreport.ipc.ProcessReportEngine data
parent pid 25104
[worker 5104] PNH started
[worker 22956] REP started
[worker 37028] BTB started
[worker 5104] PNH done, 149969 rows
[worker 37028] BTB done, 149966 rows
PNH pid 5104 exit 0 revenue 1355958.75
REP pid 22956 FAILED: timeout after 10 s
BTB pid 37028 exit 0 revenue 1359435.98
3 workers finished in 10313 ms

$ jcmd -l
34596 jdk.jcmd/sun.tools.jcmd.JCmd -l
20140 c:\Users\Admin\.vscode\extensions\redhat.java-1.59.0-win32-x64\server\plugins\org.eclipse.equinox.launcher_1.8.0.v20260804-1928.jar ...
```

## Fault-Isolation Notes

When `PNH` crashed with exit code `1`, `REP` (`1357597.86`) and `BTB` (`1359435.98`) were unaffected and still returned valid totals. If all three branches had instead been threads inside a single JVM calling `System.exit(1)`, the entire process would have terminated immediately and aborted `REP` and `BTB` as well.