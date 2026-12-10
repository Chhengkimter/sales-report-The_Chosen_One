package edu.itc.salesreport.engine;

import edu.itc.salesreport.model.MonthlyReport;
import java.nio.file.Path;
import java.time.YearMonth;

/** Generates a monthly sales report from a directory of daily CSV files. */
public interface ReportEngine {
    MonthlyReport generate(YearMonth month, Path dataDir);
}
