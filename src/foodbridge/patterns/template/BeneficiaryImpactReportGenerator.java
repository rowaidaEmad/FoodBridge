package foodbridge.patterns.template;

import java.time.LocalDate;
import java.util.*;
import foodbridge.models.operations.Distribution;
import foodbridge.models.operations.ImpactReport;
import foodbridge.models.users.Volunteer;
import foodbridge.repositories.DistributionRepository;

public final class BeneficiaryImpactReportGenerator extends AbstractReportGenerator<Distribution, ImpactReport> {
    private final DistributionRepository repository;

    public BeneficiaryImpactReportGenerator(DistributionRepository repository) {
        super("Beneficiary Impact", "Volunteer ID", "Volunteer", "Deliveries");
        this.repository = repository;
    }

    @Override protected List<Distribution> fetchData(LocalDate start, LocalDate end) {
        return repository.findBetween(start, end);
    }

    @Override protected ImpactReport calculateStatistics(List<Distribution> records) {
        Set<Integer> households = new HashSet<>();
        Map<Integer, Volunteer> volunteers = new LinkedHashMap<>();
        Map<Volunteer, Integer> counts = new LinkedHashMap<>();
        for (Distribution delivery : records) {
            households.add(delivery.getBeneficiary().getId());
            Volunteer volunteer = delivery.getVolunteer();
            if (volunteer != null) {
                // Separate database rows may contain distinct objects for one volunteer.
                Volunteer first = volunteers.computeIfAbsent(volunteer.getId(), id -> volunteer);
                counts.merge(first, 1, Integer::sum);
            }
        }
        return new ImpactReport("", households.size(), records.size(), counts);
    }

    /** Compatibility for callers that still consume the original ImpactReport model. */
    public ImpactReport impact(LocalDate start, LocalDate end) {
        validateDates(start, end);
        ImpactReport result = calculateStatistics(fetchData(start, end));
        return new ImpactReport(start + " to " + end, result.getFamiliesServed(),
                result.getDeliveryCount(), result.getDeliveriesPerVolunteer());
    }

    @Override protected String summary(ImpactReport stats) {
        return "Households served: " + stats.getFamiliesServed() + "   |   Deliveries: "
                + stats.getDeliveryCount() + "   |   Volunteers: " + stats.getDeliveriesPerVolunteer().size();
    }

    @Override protected List<List<String>> buildReportRows(ImpactReport stats) {
        List<List<String>> rows = new ArrayList<>();
        stats.getDeliveriesPerVolunteer().forEach((v, count) ->
                rows.add(List.of(String.valueOf(v.getId()), v.getName(), count.toString())));
        return rows;
    }
}
