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
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Thread-pool report engine with no shared mutable totals (Lab-04 fallback kit).
 * Each file task builds its own private BranchAccumulator, and the main thread
 * merges them after all tasks finish.
 */
public final class PoolReportEngine implements ReportEngine {
    private final TransactionParser parser = new CsvTransactionParser();
    private final int threads;

    public PoolReportEngine(int threads) {
        this.threads = threads;
    }

    private record FileResult(String branch, BranchAccumulator acc,
            List<String> invalidRows) {}

    @Override
    public MonthlyReport generate(YearMonth month, Path dataDir) {
        List<Path> files = MonthFiles.files(month, dataDir);
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            List<Future<FileResult>> futures = new ArrayList<>(files.size());
            for (Path file : files) {
                futures.add(pool.submit(() -> parseFile(file)));
            }
            Map<String, BranchAccumulator> branches = new TreeMap<>();
            List<String> invalidRows = new ArrayList<>();
            for (Future<FileResult> f : futures) {
                FileResult res = f.get();
                branches.computeIfAbsent(res.branch(),
                        b -> new BranchAccumulator()).merge(res.acc());
                invalidRows.addAll(res.invalidRows());
            }
            return ReportAssembler.assemble(month, branches, invalidRows);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        } catch (ExecutionException e) {
            throw new IllegalStateException(e.getCause());
        } finally {
            pool.shutdown();
        }
    }

    private FileResult parseFile(Path file) {
        String name = file.getFileName().toString();
        BranchAccumulator acc = new BranchAccumulator();
        List<String> invalidRows = new ArrayList<>();
        List<String> lines = MonthFiles.readLines(file);
        for (int i = 1; i < lines.size(); i++) {
            try {
                acc.add(parser.parse(lines.get(i)));
            } catch (InvalidRowException e) {
                invalidRows.add("invalid row " + name + ":" + (i + 1));
            }
        }
        return new FileResult(MonthFiles.branchOf(file), acc, invalidRows);
    }
}
