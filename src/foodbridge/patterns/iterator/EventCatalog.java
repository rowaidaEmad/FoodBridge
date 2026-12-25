package foodbridge.patterns.iterator;

import java.util.List;

import foodbridge.models.operations.Event;
import foodbridge.models.users.Volunteer;

// Iterator pattern - ConcreteAggregate
public class EventCatalog implements EventAggregate {

    private final List<Event> events;

    public EventCatalog(List<Event> events) {
        this.events = events == null ? List.of() : List.copyOf(events);
    }

    //creates iterator that traverses all events in the system
    @Override
    public EventIterator createIterator() {
        return new EventListIterator(events);
    }

    //creates iterator that traverses all  upcoming events
    @Override
    public EventIterator createUpcomingIterator() {
        return new UpcomingEventIterator(events);
    }

    //creates iterator that traverses all upcoming events that match the skills of this voln.
    public EventIterator createSkillMatchedIterator(Volunteer volunteer) {
        return new SkillMatchedEventIterator(events, volunteer);
    }

}
