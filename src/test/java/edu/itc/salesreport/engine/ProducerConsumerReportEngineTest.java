package edu.itc.salesreport.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

import edu.itc.salesreport.ingest.SalesDataGenerator;
import edu.itc.salesreport.model.MonthlyReport;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.YearMonth;
import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Challenge: the producer-consumer engine on our own BoundedBuffer. */
// a test that hangs (for example a lost poison pill) fails after 20 s
@Timeout(value = 20, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
class ProducerConsumerReportEngineTest {
    static final YearMonth MONTH = YearMonth.of(2026, 9);

    @TempDir static Path data;
    @TempDir static Path broken;
    static MonthlyReport expected;

    @BeforeAll
    static void generate() throws IOException {
        new SalesDataGenerator().generate(MONTH, 300, 42L, data);
        // one invalid row, so that the anomalies are compared as well
        Files.writeString(data.resolve("2026-09/PNH-2026-09-05.csv"),
                "PNH,2026-09-05,PNH-999999,SKU-1001,Jasmine Rice 5kg,Grocery,0,6.50,0.00,CASH\n",
                java.nio.file.StandardOpenOption.APPEND);
        expected = new SequentialReportEngine().generate(MONTH, data);

        new SalesDataGenerator().generate(MONTH, 50, 1L, broken);
        // a "file" that cannot be read: reading it throws an IOException
        Files.createDirectory(broken.resolve("2026-09/ZZZ-2026-09-31.csv"));
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 4, 8})
    void equalsSequential(int consumers) {
        // capacity 2: the buffer is often full, so put() really waits
        MonthlyReport actual =
                new ProducerConsumerReportEngine(consumers, 2).generate(MONTH, data);
        assertEquals(expected.branches(), actual.branches());
        assertEquals(expected.chain(), actual.chain());
        assertEquals(sorted(expected.anomalies()), sorted(actual.anomalies()));
    }

    @Test
    void badFileEndsTheRunInsteadOfHanging() {
        RuntimeException e = assertThrows(RuntimeException.class,
                () -> new ProducerConsumerReportEngine(4, 2).generate(MONTH, broken));
        assertInstanceOf(IOException.class, e.getCause());
    }

    private static List<String> sorted(List<String> l) {
        return l.stream().sorted().toList();
    }
}
