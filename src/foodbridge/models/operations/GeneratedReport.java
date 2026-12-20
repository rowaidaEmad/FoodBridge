package foodbridge.models.operations;

import java.util.List;
import java.util.stream.Collectors;

/** A snapshot shared by the report table and both export formats. */
public record GeneratedReport(String title, String period, String summary,
                              List<String> columns, List<List<String>> rows, String footer) {
    public GeneratedReport {
        columns = List.copyOf(columns);
        rows = rows.stream().map(List::copyOf).toList();
    }

    public String toPlainText() {
        StringBuilder text = new StringBuilder(title).append('\n').append(period).append('\n')
                .append(summary).append("\n\n").append(String.join("\t", columns)).append('\n');
        for (List<String> row : rows) text.append(String.join("\t", row)).append('\n');
        if (!footer.isEmpty()) text.append('\n').append(footer).append('\n');
        return text.toString();
    }

    public String toCsv() {
        StringBuilder csv = new StringBuilder(csvLine(columns));
        for (List<String> row : rows) csv.append(csvLine(row));
        return csv.toString();
    }

    private static String csvLine(List<String> values) {
        return values.stream().map(GeneratedReport::csvCell).collect(Collectors.joining(",")) + "\r\n";
    }

    private static String csvCell(String value) {
        // Treat user-provided names as text even when opened in a spreadsheet.
        String trimmed = value.stripLeading();
        if (!trimmed.isEmpty() && "=+-@".indexOf(trimmed.charAt(0)) >= 0) value = "'" + value;
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }
}
