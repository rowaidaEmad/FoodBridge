package foodbridge.patterns.template;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import foodbridge.models.operations.GeneratedReport;

/** T is one source record. S holds the statistics computed for this run. */
public abstract class AbstractReportGenerator<T, S> {
    private final String title;
    private final List<String> columns;

    protected AbstractReportGenerator(String title, String... columns) {
        this.title = title;
        this.columns = List.of(columns);
    }

    public final GeneratedReport generate(LocalDate start, LocalDate end) {
        validateDates(start, end);
        List<T> records = fetchData(start, end);
        S stats = calculateStatistics(records);
        return new GeneratedReport(title, start + " to " + end, summary(stats),
                columns, buildReportRows(stats), getFooter());
    }

    protected static void validateDates(LocalDate start, LocalDate end) {
        if (start == null || end == null || start.isAfter(end)) {
            throw new IllegalArgumentException("Start date must be on or before the end date.");
        }
    }

    protected abstract List<T> fetchData(LocalDate start, LocalDate end);
    protected abstract S calculateStatistics(List<T> records);
    protected abstract String summary(S stats);
    protected abstract List<List<String>> buildReportRows(S stats);

    // Optional hook for notes specific to a report.
    protected String getFooter() { return ""; }

    protected static boolean inPeriod(LocalDate date, LocalDate start, LocalDate end) {
        return !date.isBefore(start) && !date.isAfter(end);
    }

    protected static String percentage(int count, int total) {
        return total == 0 ? "—" : String.format(Locale.ROOT, "%.1f%%", 100.0 * count / total);
    }
}
