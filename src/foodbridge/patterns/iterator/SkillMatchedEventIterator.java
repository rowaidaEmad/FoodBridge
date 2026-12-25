package foodbridge.patterns.iterator;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;

import foodbridge.models.operations.Event;
import foodbridge.models.users.Volunteer;

// Iterator pattern - ConcreteIterator
/**
 * Traverses scheduled upcoming events that a specific volunteer qualifies for
 * (events with no required skill or a skill the volunteer possesses), ordered by date ascending.
 */
public class SkillMatchedEventIterator implements EventIterator {
    private final List<Event> matched;
    private int cursor;

    /** Creates a skill-matched upcoming iterator for the given volunteer at the current time. */
    public SkillMatchedEventIterator(List<Event> events, Volunteer volunteer) {
        this(events, volunteer, LocalDateTime.now());
    }

    /** Creates a skill-matched upcoming iterator for the given volunteer relative to a specific timestamp. */
    public SkillMatchedEventIterator(List<Event> events, Volunteer volunteer, LocalDateTime referenceTime) {
        Objects.requireNonNull(volunteer, "Volunteer is required.");
        LocalDateTime now = Objects.requireNonNull(referenceTime, "Reference time is required.");
        List<Event> source = events == null ? List.of() : events;
        this.matched = source.stream()
                .filter(e -> e != null && !e.isCancelled() && e.getDate() != null && !e.getDate().isBefore(now))
                .filter(e -> qualifies(volunteer, e))
                .sorted(Comparator.comparing(Event::getDate))
                .toList();
    }

    /** Returns true if the volunteer satisfies the event's required skill (if any). */
    private static boolean qualifies(Volunteer volunteer, Event event) {
        String skill = event.getRequiredSkill();
        return skill == null || skill.isBlank() || volunteer.hasSkill(skill);
    }

    @Override
    public boolean hasNext() {
        return cursor < matched.size();
    }

    @Override
    public Event next() {
        if (!hasNext()) {
            throw new NoSuchElementException("No more skill-matched events.");
        }
        return matched.get(cursor++);
    }
}
