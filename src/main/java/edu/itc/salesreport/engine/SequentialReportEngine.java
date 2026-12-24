package edu.itc.salesreport.engine;

import edu.itc.salesreport.ingest.CsvTransactionParser;
import edu.itc.salesreport.ingest.InvalidRowException;
import edu.itc.salesreport.ingest.TransactionParser;
import edu.itc.salesreport.model.MonthlyReport;
import java.nio.file.Path;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Single-threaded reference report engine (Lab-04 fallback kit). */
public final class SequentialReportEngine implements ReportEngine {
    private final TransactionParser parser = new CsvTransactionParser();

    @Override
    public MonthlyReport generate(YearMonth month, Path dataDir) {
        Map<String, BranchAccumulator> branches = new TreeMap<>();
        List<String> invalidRows = new ArrayList<>();
        for (Path file : MonthFiles.files(month, dataDir)) {
            String name = file.getFileName().toString();
            BranchAccumulator acc = branches.computeIfAbsent(
                    MonthFiles.branchOf(file), b -> new BranchAccumulator());
            List<String> lines = MonthFiles.readLines(file);
            for (int i = 1; i < lines.size(); i++) {
                try {
                    acc.add(parser.parse(lines.get(i)));
                } catch (InvalidRowException e) {
                    invalidRows.add("invalid row " + name + ":" + (i + 1));
                }
            }
        }
        return ReportAssembler.assemble(month, branches, invalidRows);
    }

    /** Usage: SequentialReportEngine [yyyy-MM] [dataDir] */
    public static void main(String[] args) {
        YearMonth month = YearMonth.parse(args.length > 0 ? args[0] : "2026-09");
        Path dir = Path.of(args.length > 1 ? args[1] : "data");
        long t0 = System.nanoTime();
        MonthlyReport r = new SequentialReportEngine().generate(month, dir);
        long ms = (System.nanoTime() - t0) / 1_000_000;
        r.branches().forEach(b -> System.out.printf(
                "%s revenue=%s receipts=%d%n", b.branch(), b.revenue(),
                b.receipts()));
        System.out.printf("CHAIN revenue=%s, %d anomalies in %d ms%n",
                r.chain().revenue(), r.anomalies().size(), ms);
    }
}
