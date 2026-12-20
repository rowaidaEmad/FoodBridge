package foodbridge.patterns.template;

import java.time.LocalDate;
import java.util.*;
import java.math.BigDecimal;
import foodbridge.models.operations.DonationRequest;
import foodbridge.repositories.DonationRequestRepository;

public final class FoodDemandReportGenerator
        extends AbstractReportGenerator<DonationRequest, Map<FoodDemandReportGenerator.Item, FoodDemandReportGenerator.Demand>> {
    public FoodDemandReportGenerator() {
        super("Food Demand", "Category", "Unit", "Requests", "Total quantity");
    }

    @Override protected List<DonationRequest> fetchData(LocalDate start, LocalDate end) {
        return new DonationRequestRepository().findAll().stream()
                .filter(item -> inPeriod(item.getDate(), start, end))
                .toList();
    }

    record Item(String category, String unit) {}
    record Demand(int requests, BigDecimal quantity) {}

    @Override protected Map<Item, Demand> calculateStatistics(List<DonationRequest> records) {
        Map<Item, Demand> demand = new LinkedHashMap<>();
        for (DonationRequest request : records) {
            Item item = new Item(request.getCategory().getName(), request.getUnit().getName());
            Demand previous = demand.getOrDefault(item, new Demand(0, BigDecimal.ZERO));
            demand.put(item, new Demand(previous.requests() + 1, previous.quantity().add(request.getQuantity())));
        }
        return demand;
    }

    @Override protected String summary(Map<Item, Demand> demand) {
        int total = demand.values().stream().mapToInt(Demand::requests).sum();
        return "Requests: " + total + "   |   Category and unit combinations: " + demand.size();
    }

    @Override protected List<List<String>> buildReportRows(Map<Item, Demand> demand) {
        List<List<String>> rows = new ArrayList<>();
        demand.forEach((item, stats) -> rows.add(List.of(item.category(), item.unit(),
                String.valueOf(stats.requests()), stats.quantity().stripTrailingZeros().toPlainString())));
        return rows;
    }

    @Override protected String getFooter() {
        return "Includes all submitted requests. Quantities in different units are kept separate.";
    }
}
