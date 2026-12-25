package foodbridge.patterns.iterator;

import java.util.List;
import java.util.NoSuchElementException;

import foodbridge.models.operations.Event;

// Iterator pattern - ConcreteIterator

 //traverses all event elements in sequential order without filtering.
public class EventListIterator implements EventIterator {
    private final List<Event> events;
    private int cursor;

    public EventListIterator(List<Event> events) {
        this.events = events == null ? List.of() : List.copyOf(events);
    }

    @Override
    public boolean hasNext() {
        return cursor < events.size();
    }

    @Override
    public Event next() {
        if (!hasNext()) {
            throw new NoSuchElementException("No more events.");
        }
        return events.get(cursor++);
    }
}
