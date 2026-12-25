package foodbridge.patterns.iterator;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;

import foodbridge.models.operations.Event;
import foodbridge.models.operations.EventRegistration;

// Iterator pattern - ConcreteIterator
/**
 * Traverses a volunteer's EventRegistration records and yields each underlying Event,
 * optionally filtering to scheduled upcoming events sorted chronologically.
 */
public class RegistrationEventIterator implements EventIterator {
    private final List<EventRegistration> registrations;
    private int cursor;

    /** Creates an iterator yielding the Event of every registration in order. */
    public RegistrationEventIterator(List<EventRegistration> registrations) {
        this(registrations, false, LocalDateTime.now());
    }

    /** Creates an iterator over registrations, optionally filtering to upcoming scheduled events. */
    public RegistrationEventIterator(List<EventRegistration> registrations, boolean upcomingOnly) {
        this(registrations, upcomingOnly, LocalDateTime.now());
    }

    /** Creates an iterator over registrations with an explicit reference time for upcoming filtering. */
    public RegistrationEventIterator(List<EventRegistration> registrations, boolean upcomingOnly,
            LocalDateTime referenceTime) {

        LocalDateTime now = Objects.requireNonNull(referenceTime, "Reference time is required.");
        List<EventRegistration> source = registrations == null ? List.of() : registrations;

        if (upcomingOnly) {
            this.registrations = source.stream()
                    .filter(r -> r != null && r.getEvent() != null
                            && !r.getEvent().isCancelled()
                            && r.getEvent().getDate() != null
                            && !r.getEvent().getDate().isBefore(now))
                    .sorted(Comparator.comparing(r -> r.getEvent().getDate())).toList();
        } else {
            this.registrations = source.stream()
                    .filter(r -> r != null && r.getEvent() != null)
                    .toList();
        }
    }

    @Override
    public boolean hasNext() {
        return cursor < registrations.size();
    }

    @Override
    public Event next() {
        if (!hasNext()) {
            throw new NoSuchElementException("No more registered events.");
        }
        return registrations.get(cursor++).getEvent();
    }
}
