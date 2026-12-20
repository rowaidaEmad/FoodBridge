package foodbridge.patterns.template;

import java.time.LocalDate;
import java.util.*;
import foodbridge.models.operations.Distribution;
import foodbridge.repositories.DistributionRepository;

public final class DistributionActivityReportGenerator
        extends AbstractReportGenerator<Distribution, Map<LocalDate, Integer>> {
    public DistributionActivityReportGenerator() {
        super("Distribution Activity", "Date", "Deliveries");
    }

    @Override protected List<Distribution> fetchData(LocalDate start, LocalDate end) {
        return new DistributionRepository().findBetween(start, end);
    }

    @Override protected Map<LocalDate, Integer> calculateStatistics(List<Distribution> records) {
        Map<LocalDate, Integer> daily = new TreeMap<>();
        for (Distribution delivery : records) {
            daily.merge(delivery.getDate(), 1, Integer::sum);
        }
        return daily;
    }

    @Override protected String summary(Map<LocalDate, Integer> daily) {
        if (daily.isEmpty()) return "No deliveries in this period.";
        int total = daily.values().stream().mapToInt(Integer::intValue).sum();
        LocalDate busiest = Collections.max(daily.entrySet(), Map.Entry.comparingByValue()).getKey();
        return String.format(Locale.ROOT, "Deliveries: %d   |   Active days: %d   |   Average per active day: %.1f   |   Busiest day: %s",
                total, daily.size(), (double) total / daily.size(), busiest);
    }

    @Override protected List<List<String>> buildReportRows(Map<LocalDate, Integer> daily) {
        List<List<String>> rows = new ArrayList<>();
        daily.forEach((date, count) -> rows.add(List.of(date.toString(), count.toString())));
        return rows;
    }
}
