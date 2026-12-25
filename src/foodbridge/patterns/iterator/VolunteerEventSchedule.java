package foodbridge.patterns.iterator;

import java.util.List;

import foodbridge.models.operations.EventRegistration;

// Iterator pattern - ConcreteAggregate
/**
 * ConcreteAggregate backed by a volunteer's EventRegistration rows (My Registrations).
 * Hides EventRegistration traversal behind the same EventAggregate / EventIterator contract.
 */
public class VolunteerEventSchedule implements EventAggregate {
    private final List<EventRegistration> registrations;

    public VolunteerEventSchedule(List<EventRegistration> registrations) {
        this.registrations = registrations == null ? List.of() : List.copyOf(registrations);
    }

    /** Creates an iterator yielding every registered event. */
    @Override
    public EventIterator createIterator() {
        return new RegistrationEventIterator(registrations, false);
    }

    /** Creates an iterator yielding only scheduled upcoming registered events sorted by date. */
    @Override
    public EventIterator createUpcomingIterator() {
        return new RegistrationEventIterator(registrations, true);
    }
}
