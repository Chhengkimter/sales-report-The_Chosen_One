package edu.itc.salesreport.engine;

import edu.itc.salesreport.model.BranchSummary;
import edu.itc.salesreport.model.MonthlyReport;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * The last step of every engine: branch totals to a MonthlyReport.
 * Same steps as the end of SequentialReportEngine.generate.
 * Call it only after all worker threads have finished.
 */
public final class ReportAssembler {
    private ReportAssembler() {}

    public static MonthlyReport assemble(YearMonth month,
            Map<String, BranchAccumulator> branches,
            List<String> invalidRows) {
        var anomalies = new ArrayList<String>(invalidRows);
        var chain = new BranchAccumulator();
        var summaries = new ArrayList<BranchSummary>();
        new TreeMap<>(branches).forEach((branch, acc) -> {
            summaries.add(acc.toSummary(branch));
            anomalies.addAll(dayAnomalies(branch, acc.dailyRevenue()));
            chain.merge(acc);
        });
        return new MonthlyReport(month, List.copyOf(summaries),
                chain.toSummary("CHAIN"), List.copyOf(anomalies));
    }

    /**
     * Lab-06: the same last step for engines that collect BranchTotals.
     * Branches are sorted by name, like in the other assemble method.
     */
    public static MonthlyReport assemble(YearMonth month,
            Map<String, BranchTotals> perBranch) {
        var anomalies = new ArrayList<String>();
        var chain = new BranchTotals();
        var summaries = new ArrayList<BranchSummary>();
        new TreeMap<>(perBranch).forEach((branch, totals) -> {
            summaries.add(totals.toSummary(branch));
            if (totals.invalidRows() > 0) {
                anomalies.add(branch + ": " + totals.invalidRows()
                        + " invalid rows");
            }
            chain.merge(totals);
        });
        return new MonthlyReport(month, List.copyOf(summaries),
                chain.toSummary("CHAIN"), List.copyOf(anomalies));
    }

    /** Days whose revenue is more than 3 standard deviations from the mean. */
    static List<String> dayAnomalies(String branch,
                                     Map<LocalDate, BigDecimal> days) {
        double[] v = days.values().stream()
                .mapToDouble(BigDecimal::doubleValue).toArray();
        double mean = java.util.Arrays.stream(v).average().orElse(0);
        double sd = Math.sqrt(java.util.Arrays.stream(v)
                .map(x -> (x - mean) * (x - mean)).average().orElse(0));
        return new TreeMap<>(days).entrySet().stream()
                .filter(e -> sd > 0 && Math.abs(
                        e.getValue().doubleValue() - mean) > 3 * sd)
                .map(e -> branch + " " + e.getKey() + " revenue "
                        + e.getValue() + " deviates > 3 sd")
                .toList();
    }
}