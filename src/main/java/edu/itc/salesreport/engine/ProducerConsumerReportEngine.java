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
 * Lab-04 producer-consumer engine, built for the Lab-05 challenge on our own
 * BoundedBuffer (wait/notifyAll) instead of ArrayBlockingQueue.
 * The calling thread reads the files (producer, I/O); N consumer threads parse
 * them (CPU) into their OWN accumulators; one poison pill per consumer ends
 * the run, also after a read error (the pills are put in finally).
 */
public final class ProducerConsumerReportEngine implements ReportEngine {
    private final TransactionParser parser = new CsvTransactionParser();
    private final int consumers;
    private final int capacity;

    public ProducerConsumerReportEngine(int consumers, int capacity) {
        this.consumers = consumers;
        this.capacity = capacity;
    }

    /** The lines of one file. A null file is the poison pill. */
    private record FileLines(Path file, List<String> lines) {}

    private static final FileLines POISON = new FileLines(null, List.of());

    /** What one consumer returns: its own totals and invalid rows. */
    private record Part(Map<String, BranchAccumulator> branches,
                        List<String> invalidRows) {}

    @Override
    public MonthlyReport generate(YearMonth month, Path dataDir) {
        List<Path> files = MonthFiles.files(month, dataDir);
        BoundedBuffer<FileLines> queue = new BoundedBuffer<>(capacity);
        ExecutorService pool = Executors.newFixedThreadPool(consumers);
        try {
            List<Future<Part>> parts = new ArrayList<>();
            for (int i = 0; i < consumers; i++) {
                parts.add(pool.submit(() -> consume(queue)));
            }
            try {
                for (Path file : files) {
                    queue.put(new FileLines(file, MonthFiles.readLines(file)));
                }
            } finally {
                for (int i = 0; i < consumers; i++) {   // one pill each
                    queue.put(POISON);
                }
            }
            Map<String, BranchAccumulator> branches = new TreeMap<>();
            List<String> invalidRows = new ArrayList<>();
            for (Future<Part> f : parts) {
                Part part = f.get();
                part.branches().forEach((b, acc) -> branches
                        .computeIfAbsent(b, k -> new BranchAccumulator())
                        .merge(acc));
                invalidRows.addAll(part.invalidRows());
            }
            invalidRows.sort(null);          // same order whatever thread found them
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

    /** One consumer: takes files until it takes the poison pill. */
    private Part consume(BoundedBuffer<FileLines> queue)
            throws InterruptedException {
        Map<String, BranchAccumulator> mine = new TreeMap<>();  // only this thread
        List<String> invalid = new ArrayList<>();
        while (true) {
            FileLines fl = queue.take();
            if (fl == POISON) {
                break;
            }
            String name = fl.file().getFileName().toString();
            BranchAccumulator acc = mine.computeIfAbsent(
                    MonthFiles.branchOf(fl.file()),
                    b -> new BranchAccumulator());
            for (int i = 1; i < fl.lines().size(); i++) {
                try {
                    acc.add(parser.parse(fl.lines().get(i)));
                } catch (InvalidRowException e) {
                    invalid.add("invalid row " + name + ":" + (i + 1));
                }
            }
        }
        return new Part(mine, invalid);
    }
}
