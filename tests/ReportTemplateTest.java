import java.time.LocalDate;
import java.util.List;
import foodbridge.controllers.ReportController;
import foodbridge.controllers.ReportController.ReportType;
import foodbridge.models.operations.GeneratedReport;

/** Uses the isolated beneficiary workflow fixtures after requests and deliveries are recorded. */
final class ReportTemplateTest {
    static void run(ReportController reports, int recipient, LocalDate today) throws Exception {
        LocalDate past = today.minusYears(1);
        for (ReportType type : ReportType.values()) {
            BeneficiaryModuleTest.rejects(IllegalArgumentException.class,
                    () -> reports.generate(type, today, past), "Invalid range: " + type);
            BeneficiaryModuleTest.rejects(IllegalArgumentException.class,
                    () -> reports.generate(type, null, today), "Missing start: " + type);
            GeneratedReport empty = reports.generate(type, past, past);
            check(empty.rows().isEmpty() && !empty.toPlainText().contains("NaN"), "Empty period: " + type);
        }
        GeneratedReport impact = reports.generate(ReportType.IMPACT, today, today);
        check(impact.summary().contains("Households served: 2") && impact.rows().get(0).get(2).equals("2"),
                "Distinct households and repeat volunteer");

        GeneratedReport status = reports.generate(ReportType.STATUS, today, today);
        check(status.rows().contains(List.of("APPROVED", "1", "50.0%"))
                && status.rows().contains(List.of("REJECTED", "1", "50.0%")), "Status percentages");

        GeneratedReport demand = reports.generate(ReportType.DEMAND, today, today);
        check(demand.rows().size() == 1 && demand.rows().get(0).subList(2, 4).equals(List.of("2", "6.125")),
                "Precise quantities for matching units");
        int extraId = BeneficiaryModuleTest.sqlId("INSERT INTO donation_requests(beneficiary_id,category_id,unit_id,quantity) "
                + "SELECT beneficiary_id,category_id,(SELECT id FROM units WHERE id<>r.unit_id LIMIT 1),10 "
                + "FROM donation_requests r LIMIT 1 RETURNING id");
        check(reports.generate(ReportType.DEMAND, today, today).rows().size() == 2, "Separate units");

        BeneficiaryModuleTest.sql("DELETE FROM donation_requests WHERE id=" + extraId);

        GeneratedReport daily = reports.generate(ReportType.ACTIVITY, today.minusDays(1), today);
        check(daily.rows().equals(List.of(List.of(today.minusDays(1).toString(), "1"),
                List.of(today.toString(), "3"))), "Daily counts in chronological order");

        BeneficiaryModuleTest.sql("INSERT INTO notifications(recipient_user_id,message,status,channel,delivery_status) "
                + "VALUES (" + recipient + ",'one','PENDING','EMAIL','SENT'),("
                + recipient + ",'two','READ','EMAIL','FAILED')");
        GeneratedReport messages = reports.generate(ReportType.NOTIFICATIONS, today, today);
        check(messages.rows().contains(List.of("EMAIL", "2", "1", "1", "50.0%")), "Delivery vs read status");
        check(messages.toPlainText().contains(messages.footer()) && messages.toPlainText().contains("EMAIL"),
                "Text export includes data and notes");
        GeneratedReport special = new GeneratedReport("Test", "", "", List.of("Name"),
                List.of(List.of("Lee, \"Jo\""), List.of("=1+2")), "");
        check(special.toCsv().equals("\"Name\"\r\n\"Lee, \"\"Jo\"\"\"\r\n\"'=1+2\"\r\n"), "CSV escaping");
    }

    private static void check(boolean ok, String message) {
        BeneficiaryModuleTest.check(ok, message);
    }
}
