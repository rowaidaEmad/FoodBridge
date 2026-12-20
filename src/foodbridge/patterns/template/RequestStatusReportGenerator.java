package foodbridge.patterns.template;

import java.time.LocalDate;
import java.util.*;
import foodbridge.models.operations.DonationRequest;
import foodbridge.repositories.DonationRequestRepository;

public final class RequestStatusReportGenerator
        extends AbstractReportGenerator<DonationRequest, Map<String, Integer>> {
    public RequestStatusReportGenerator() {
        super("Request Status", "Status", "Requests", "Share");
    }

    @Override protected List<DonationRequest> fetchData(LocalDate start, LocalDate end) {
        return new DonationRequestRepository().findAll().stream()
                .filter(item -> inPeriod(item.getDate(), start, end))
                .toList();
    }

    @Override protected Map<String, Integer> calculateStatistics(List<DonationRequest> records) {
        Map<String, Integer> counts = new TreeMap<>();
        for (DonationRequest request : records) {
            counts.merge(request.getStatus(), 1, Integer::sum);
        }
        return counts;
    }

    private int total(Map<String, Integer> counts) {
        return counts.values().stream().mapToInt(Integer::intValue).sum();
    }

    @Override protected String summary(Map<String, Integer> counts) {
        return "Requests: " + total(counts) + "   |   Pending: " + counts.getOrDefault("PENDING", 0);
    }

    @Override protected List<List<String>> buildReportRows(Map<String, Integer> counts) {
        int total = total(counts);
        List<List<String>> rows = new ArrayList<>();
        counts.forEach((status, count) -> rows.add(List.of(status, count.toString(), percentage(count, total))));
        return rows;
    }

    @Override protected String getFooter() {
        return "Current status of requests submitted during the selected period.";
    }
}
