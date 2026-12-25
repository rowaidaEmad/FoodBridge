package foodbridge.patterns.iterator;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;

import foodbridge.models.operations.Event;

// Iterator pattern - ConcreteIterator
/**
 * Traverses only scheduled upcoming events (excluding cancelled and past events),
 * ordered chronologically by event date ascending.
 */
public class UpcomingEventIterator implements EventIterator {
    private final List<Event> upcoming;
    private int cursor;

    /** Creates an iterator over upcoming scheduled events relative to the current time. */
    public UpcomingEventIterator(List<Event> events) {
        this(events, LocalDateTime.now());
    }


    /** Creates an iterator over upcoming scheduled events relative to a specific timestamp. */
    public UpcomingEventIterator(List<Event> events, LocalDateTime referenceTime) {
        LocalDateTime now = Objects.requireNonNull(referenceTime, "Reference time is required.");
        List<Event> source = events == null ? List.of() : events;
        this.upcoming = source.stream()
                .filter(e -> e != null && !e.isCancelled() && e.getDate() != null && !e.getDate().isBefore(now))
                .sorted(Comparator.comparing(Event::getDate))
                .toList();
    }

    @Override
    public boolean hasNext() {
        return cursor < upcoming.size();
    }

    @Override
    public Event next() {
        if (!hasNext()) {
            throw new NoSuchElementException("No more upcoming events.");
        }
        return upcoming.get(cursor++);
    }
}
