package foodbridge.patterns.template;

import java.time.LocalDate;
import java.util.*;
import foodbridge.models.operations.Notification;
import foodbridge.repositories.NotificationRepository;

public final class NotificationDeliveryReportGenerator
        extends AbstractReportGenerator<Notification, Map<String, NotificationDeliveryReportGenerator.Counts>> {
    public NotificationDeliveryReportGenerator() {
        super("Notification Delivery", "Channel", "Total", "Sent", "Failed", "Success rate");
    }

    @Override protected List<Notification> fetchData(LocalDate start, LocalDate end) {
        return new NotificationRepository().findAll().stream()
                .filter(item -> inPeriod(item.getCreatedAt().toLocalDate(), start, end))
                .toList();
    }

    static class Counts {
        int total;
        int sent;
        int failed;
    }

    @Override protected Map<String, Counts> calculateStatistics(List<Notification> records) {
        Map<String, Counts> channels = new TreeMap<>();
        for (Notification message : records) {
            Counts counts = channels.computeIfAbsent(message.getChannel(), key -> new Counts());
            counts.total++;
            if ("SENT".equals(message.getDeliveryStatus())) counts.sent++;
            if ("FAILED".equals(message.getDeliveryStatus())) counts.failed++;
        }
        return channels;
    }

    @Override protected String summary(Map<String, Counts> channels) {
        int total = channels.values().stream().mapToInt(c -> c.total).sum();
        return "Notifications: " + total + "   |   Channels: " + channels.size();
    }

    @Override protected List<List<String>> buildReportRows(Map<String, Counts> channels) {
        List<List<String>> rows = new ArrayList<>();
        channels.forEach((channel, counts) -> rows.add(List.of(channel, String.valueOf(counts.total),
                String.valueOf(counts.sent), String.valueOf(counts.failed), percentage(counts.sent, counts.total))));
        return rows;
    }

    @Override protected String getFooter() {
        return "Sent indicates a recorded send, not a read receipt. Legacy records default to sent in-app.";
    }
}
