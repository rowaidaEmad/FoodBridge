package foodbridge.views.admin;

import java.awt.BorderLayout;
import java.time.LocalDate;

import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;

import foodbridge.controllers.ReportController;
import foodbridge.views.ModuleView;
import foodbridge.views.UITheme;

/** Admin program impact activity report; quantities are never assumed to be meals. */
public class ImpactReportView extends ModuleView {
    private final ReportController controller;
    private final JTextField start = new JTextField(LocalDate.now().withDayOfMonth(1).toString());
    private final JTextField end = new JTextField(LocalDate.now().toString());
    private final JLabel summary = new JLabel("Choose a date range and click Generate report.");
    private final DefaultTableModel rows = tableModel("Volunteer ID", "Volunteer", "Deliveries");

    public ImpactReportView(ReportController controller) {
        super("FoodBridge - Impact report", 920, 660);
        this.controller = controller;

        JPanel dates = form();
        field(dates, "Start date (yyyy-MM-dd)", start);
        field(dates, "End date (yyyy-MM-dd)", end);
        JPanel filterCard = UITheme.titledCard("Report Period", dates);
        filterCard.add(UITheme.actionBar(primaryButton("Generate report", this::refresh)), BorderLayout.SOUTH);

        summary.setFont(UITheme.FONT_SECTION);
        summary.setForeground(UITheme.PRIMARY_HOVER);
        JPanel summaryCard = UITheme.cardPanel();
        summaryCard.setBackground(UITheme.PRIMARY_TINT);
        summaryCard.add(summary, BorderLayout.CENTER);

        content.add(filterCard, BorderLayout.NORTH);
        content.add(UITheme.titledCard("Deliveries per Volunteer", scroll(table(rows))), BorderLayout.CENTER);
        content.add(summaryCard, BorderLayout.SOUTH);
    }

    @Override
    protected void refresh() {
        try {
            LocalDate from = LocalDate.parse(start.getText().trim());
            LocalDate to = LocalDate.parse(end.getText().trim());
            task(() -> controller.generateReport(from, to), report -> {
                summary.setText("Households served: " + report.getFamiliesServed()
                        + "   |   Deliveries: " + report.getDeliveryCount()
                        + "   |   Meals: N/A (no counting rule defined)");
                rows.setRowCount(0);
                report.getDeliveriesPerVolunteer()
                        .forEach((v, count) -> rows.addRow(new Object[] { v.getId(), v.getName(), count }));
            });
        } catch (RuntimeException e) {
            error(e);
        }
    }
}
