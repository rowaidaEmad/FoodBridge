package foodbridge.models.operations;

import java.util.List;

/** A snapshot shared by the report table and both export formats. */
public record GeneratedReport(String title, String period, String summary,
                              List<String> columns, List<List<String>> rows, String footer) {
    public GeneratedReport {
        columns = List.copyOf(columns);
        rows = rows.stream().map(List::copyOf).toList();
    }
}
