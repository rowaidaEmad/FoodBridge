package foodbridge.controllers;

import java.time.LocalDate;
import java.util.Objects;
import foodbridge.models.enums.AdminPermission;
import foodbridge.models.operations.GeneratedReport;
import foodbridge.models.operations.ImpactReport;
import foodbridge.patterns.proxy.AccessGuard;
import foodbridge.patterns.template.*;
import foodbridge.repositories.DistributionRepository;
import foodbridge.services.AdminService;

public class ReportController {
    public enum ReportType {
        IMPACT("Beneficiary Impact"), STATUS("Request Status"), DEMAND("Food Demand"),
        ACTIVITY("Distribution Activity"), NOTIFICATIONS("Notification Delivery");

        private final String label;
        ReportType(String label) { this.label = label; }
        @Override public String toString() { return label; }
    }

    private final AccessGuard guard;
    private final BeneficiaryImpactReportGenerator impact;

    public ReportController() { this(new AuthController()); }
    public ReportController(AuthController auth) { this(auth, new DistributionRepository()); }
    public ReportController(AuthController auth, DistributionRepository distributions) {
        guard = new AccessGuard(auth, new AdminService());
        impact = new BeneficiaryImpactReportGenerator(Objects.requireNonNull(distributions));
    }

    public void requireReportAccess() {
        guard.requireAdminPermission(AdminPermission.VIEW_REPORTS);
    }

    public GeneratedReport generate(ReportType type, LocalDate start, LocalDate end) {
        requireReportAccess();
        AbstractReportGenerator<?, ?> generator = switch (type) {
            case IMPACT -> impact;
            case STATUS -> new RequestStatusReportGenerator();
            case DEMAND -> new FoodDemandReportGenerator();
            case ACTIVITY -> new DistributionActivityReportGenerator();
            case NOTIFICATIONS -> new NotificationDeliveryReportGenerator();
        };
        return generator.generate(start, end);
    }

    /** Compatibility entry point: period format is yyyy-MM-dd..yyyy-MM-dd. */
    public ImpactReport generateReport(String period) {
        String[] dates = period == null ? new String[0] : period.split("\\.\\.", -1);
        if (dates.length != 2) throw new IllegalArgumentException("Use yyyy-MM-dd..yyyy-MM-dd for the report period.");
        return generateReport(LocalDate.parse(dates[0].trim()), LocalDate.parse(dates[1].trim()));
    }

    public ImpactReport generateReport(LocalDate start, LocalDate end) {
        requireReportAccess();
        return impact.impact(start, end);
    }
}
