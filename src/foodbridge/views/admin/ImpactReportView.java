package foodbridge.views.admin;

import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.time.LocalDate;
import java.util.Locale;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import foodbridge.controllers.ReportController;
import foodbridge.controllers.ReportController.ReportType;
import foodbridge.models.operations.GeneratedReport;
import foodbridge.views.DatePicker;
import foodbridge.views.ModuleView;
import foodbridge.views.UITheme;

public class ImpactReportView extends ModuleView {
    private final ReportController controller;
    private final JComboBox<ReportType> type = new JComboBox<>(ReportType.values());
    private final DatePicker start = new DatePicker();
    private final DatePicker end = new DatePicker();
    private final JLabel heading = new JLabel();
    private final JLabel summary = new JLabel();
    private final JLabel footer = new JLabel();
    private final DefaultTableModel rows = tableModel();
    private GeneratedReport displayed;

    public ImpactReportView(ReportController controller) {
        super("FoodBridge - Impact report", 960, 720);
        this.controller = controller;
        start.setDate(LocalDate.now().withDayOfMonth(1));
        end.setDate(LocalDate.now());

        JPanel filters = form();
        field(filters, "Report type", type);
        field(filters, "Start date", start);
        field(filters, "End date", end);
        JPanel controls = UITheme.titledCard("Report settings", filters);
        controls.add(UITheme.actionBar(primaryButton("Generate report", this::refresh),
                button("Export TXT", () -> export("txt")), button("Export CSV", () -> export("csv"))),
                BorderLayout.SOUTH);
        content.add(controls, BorderLayout.NORTH);

        JPanel labels = new JPanel(new GridLayout(2, 1, 0, 5));
        labels.setOpaque(false);
        heading.setFont(UITheme.FONT_BODY_BOLD);
        labels.add(heading);
        labels.add(summary);
        JPanel results = new JPanel(new BorderLayout(0, 10));
        results.setOpaque(false);
        results.add(labels, BorderLayout.NORTH);
        results.add(scroll(table(rows)), BorderLayout.CENTER);
        results.add(footer, BorderLayout.SOUTH);
        content.add(UITheme.titledCard("Results", results), BorderLayout.CENTER);
        type.addActionListener(event -> refresh());
    }

    @Override protected void refresh() {
        ReportType selected = (ReportType) type.getSelectedItem();
        LocalDate from = start.getDate();
        LocalDate to = end.getDate();
        displayed = null;
        heading.setText("");
        summary.setText("");
        footer.setText("");
        rows.setRowCount(0);
        rows.setColumnCount(0);
        task(() -> controller.generate(selected, from, to), report -> {
            displayed = report;
            heading.setText(report.title() + "   |   " + report.period());
            summary.setText(report.summary());
            rows.setColumnIdentifiers(report.columns().toArray());
            report.rows().forEach(row -> rows.addRow(row.toArray()));
            footer.setText(report.footer());
        });
    }

    private void export(String format) {
        GeneratedReport report = displayed;
        if (report == null) {
            message("Generate a report before exporting.");
            return;
        }
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new File(report.title() + " " + report.period() + "." + format));
        if (chooser.showSaveDialog(frame) != JFileChooser.APPROVE_OPTION) return;
        File selected = chooser.getSelectedFile();
        File output = selected.getName().toLowerCase(Locale.ROOT).endsWith("." + format)
                ? selected : new File(selected.getPath() + "." + format);
        if (output.exists() && JOptionPane.showConfirmDialog(frame, "Replace " + output.getName() + "?",
                "Export report", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        task(() -> {
            controller.requireReportAccess();
            try {
                return Files.writeString(output.toPath(), format.equals("csv") ? report.toCsv() : report.toPlainText());
            } catch (IOException e) {
                throw new IllegalStateException("Could not export report: " + e.getMessage(), e);
            }
        }, path -> message("Saved report to " + path));
    }
}
