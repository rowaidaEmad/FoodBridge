import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;

import foodbridge.models.lookups.EventType;
import foodbridge.models.operations.Event;
import foodbridge.models.operations.EventRegistration;
import foodbridge.models.users.Volunteer;
import foodbridge.patterns.iterator.EventAggregate;
import foodbridge.patterns.iterator.EventCatalog;
import foodbridge.patterns.iterator.EventIterator;
import foodbridge.patterns.iterator.EventListIterator;
import foodbridge.patterns.iterator.RegistrationEventIterator;
import foodbridge.patterns.iterator.SkillMatchedEventIterator;
import foodbridge.patterns.iterator.UpcomingEventIterator;
import foodbridge.patterns.iterator.VolunteerEventSchedule;

/**
 * Unit tests for the Iterator pattern (EventAggregate, EventCatalog, VolunteerEventSchedule,
 * EventIterator, EventListIterator, UpcomingEventIterator, SkillMatchedEventIterator,
 * and RegistrationEventIterator).
 */
public class IteratorPatternTest {
    private static int assertions;

    public static void main(String[] args) {
        LocalDateTime now = LocalDateTime.now().withSecond(0).withNano(0);

        Event pastEvent = event(1, "Past Drive", now.minusDays(2), Event.SCHEDULED, null);
        Event cancelledEvent = event(2, "Cancelled Gala", now.plusDays(1), Event.CANCELLED, null);
        Event lateOpenEvent = event(3, "Late Open Drive", now.plusDays(5), Event.SCHEDULED, null);
        Event earlyDrivingEvent = event(4, "Early Driving Shift", now.plusDays(1), Event.SCHEDULED, "Driving");
        Event midMedicalEvent = event(5, "Mid First Aid Camp", now.plusDays(3), Event.SCHEDULED, "First Aid");

        List<Event> rawEvents = new ArrayList<>(List.of(
                pastEvent, cancelledEvent, lateOpenEvent, earlyDrivingEvent, midMedicalEvent));

        Volunteer driver = new Volunteer();
        driver.setId(10);
        driver.setName("Driver Volunteer");
        driver.setSkills(List.of("Driving"));

        // 1. EventCatalog + EventListIterator (sequential, defensive snapshot, independent cursors)
        EventCatalog catalog = new EventCatalog(rawEvents);
        rawEvents.clear(); // must not affect catalog snapshot
        List<String> allTitles = drainTitles(catalog.createIterator());
        check(allTitles.equals(List.of(
                "Past Drive", "Cancelled Gala", "Late Open Drive", "Early Driving Shift", "Mid First Aid Camp")),
                "EventCatalog.createIterator() should traverse all 5 events in original order");

        EventIterator cursorA = catalog.createIterator();
        EventIterator cursorB = catalog.createIterator();
        check(cursorA.next().getId() == 1 && cursorB.next().getId() == 1,
                "Two iterators on the same EventCatalog must maintain independent cursors");
        check(cursorA.next().getId() == 2 && cursorB.next().getId() == 2,
                "Advancing one iterator must not move another iterator");

        // 2. UpcomingEventIterator (excludes cancelled & past, sorted by date ascending)
        EventIterator upcoming = new UpcomingEventIterator(
                List.of(pastEvent, cancelledEvent, lateOpenEvent, earlyDrivingEvent, midMedicalEvent), now);
        check(drainTitles(upcoming).equals(List.of(
                "Early Driving Shift", "Mid First Aid Camp", "Late Open Drive")),
                "UpcomingEventIterator should skip past/cancelled and sort chronologically");

        EventIterator catalogUpcoming = catalog.createUpcomingIterator();
        check(drainTitles(catalogUpcoming).size() == 3,
                "EventCatalog.createUpcomingIterator() should return the 3 future scheduled events");

        // 3. SkillMatchedEventIterator (skips cancelled, past, and unmet requiredSkill)
        EventIterator matched = new SkillMatchedEventIterator(
                List.of(pastEvent, cancelledEvent, lateOpenEvent, earlyDrivingEvent, midMedicalEvent), driver, now);
        check(drainTitles(matched).equals(List.of("Early Driving Shift", "Late Open Drive")),
                "SkillMatchedEventIterator should include open & matching-skill upcoming events only");

        EventIterator catalogMatched = catalog.createSkillMatchedIterator(driver);
        check(drainTitles(catalogMatched).equals(List.of("Early Driving Shift", "Late Open Drive")),
                "EventCatalog.createSkillMatchedIterator() should exclude First Aid event for Driving-only volunteer");

        // 4. VolunteerEventSchedule + RegistrationEventIterator (backed by List<EventRegistration>)
        List<EventRegistration> regs = List.of(
                new EventRegistration(lateOpenEvent, driver),
                new EventRegistration(pastEvent, driver),
                new EventRegistration(cancelledEvent, driver),
                new EventRegistration(earlyDrivingEvent, driver));
        VolunteerEventSchedule schedule = new VolunteerEventSchedule(regs);

        check(drainTitles(schedule.createIterator()).equals(List.of(
                "Late Open Drive", "Past Drive", "Cancelled Gala", "Early Driving Shift")),
                "VolunteerEventSchedule.createIterator() should yield all 4 registered events");

        EventIterator regUpcoming = new RegistrationEventIterator(regs, true, now);
        check(drainTitles(regUpcoming).equals(List.of("Early Driving Shift", "Late Open Drive")),
                "RegistrationEventIterator(upcomingOnly=true) should skip past/cancelled and sort chronologically");

        check(drainTitles(schedule.createUpcomingIterator()).equals(List.of("Early Driving Shift", "Late Open Drive")),
                "VolunteerEventSchedule.createUpcomingIterator() should return upcoming registered events in date order");

        // 5. Polymorphic client working against EventAggregate (works identically on both ConcreteAggregates)
        check(countViaAggregate(catalog, false) == 5,
                "Client using EventAggregate should read 5 total events from EventCatalog");
        check(countViaAggregate(catalog, true) == 3,
                "Client using EventAggregate should read 3 upcoming events from EventCatalog");
        check(countViaAggregate(schedule, false) == 4,
                "Client using EventAggregate should read 4 total events from VolunteerEventSchedule");
        check(countViaAggregate(schedule, true) == 2,
                "Client using EventAggregate should read 2 upcoming events from VolunteerEventSchedule");

        // 6. Empty collections & NoSuchElementException past end
        EventIterator emptyList = new EventListIterator(List.of());
        check(!emptyList.hasNext(), "Empty EventListIterator should report hasNext() == false");
        expects(NoSuchElementException.class, emptyList::next,
                "Calling next() on exhausted EventListIterator must throw NoSuchElementException");

        EventIterator emptyUpcoming = new UpcomingEventIterator(List.of(pastEvent, cancelledEvent), now);
        check(!emptyUpcoming.hasNext(), "UpcomingEventIterator with no future scheduled events should be empty");
        expects(NoSuchElementException.class, emptyUpcoming::next,
                "Calling next() on exhausted UpcomingEventIterator must throw NoSuchElementException");

        EventIterator emptyMatched = new SkillMatchedEventIterator(List.of(midMedicalEvent), driver, now);
        check(!emptyMatched.hasNext(), "SkillMatchedEventIterator with no matching events should be empty");
        expects(NoSuchElementException.class, emptyMatched::next,
                "Calling next() on exhausted SkillMatchedEventIterator must throw NoSuchElementException");

        EventIterator emptyRegs = new RegistrationEventIterator(List.of(), false, now);
        check(!emptyRegs.hasNext(), "Empty RegistrationEventIterator should report hasNext() == false");
        expects(NoSuchElementException.class, emptyRegs::next,
                "Calling next() on exhausted RegistrationEventIterator must throw NoSuchElementException");

        System.out.println("PASS: " + assertions + " Iterator Pattern assertions.");
    }

    private static int countViaAggregate(EventAggregate aggregate, boolean upcomingOnly) {
        EventIterator iterator = upcomingOnly ? aggregate.createUpcomingIterator() : aggregate.createIterator();
        int count = 0;
        while (iterator.hasNext()) {
            iterator.next();
            count++;
        }
        return count;
    }

    private static List<String> drainTitles(EventIterator iterator) {
        List<String> titles = new ArrayList<>();
        while (iterator.hasNext()) {
            titles.add(iterator.next().getTitle());
        }
        return titles;
    }

    private static Event event(int id, String title, LocalDateTime date, String status, String skill) {
        Event e = new Event();
        e.setId(id);
        e.setTitle(title);
        e.setDate(date);
        e.setStatus(status);
        e.setRequiredSkill(skill);
        e.setType(new EventType(1, "Food Distribution"));
        return e;
    }

    private static void check(boolean condition, String message) {
        assertions++;
        if (!condition) {
            throw new AssertionError("FAILED: " + message);
        }
    }

    private static void expects(Class<? extends Throwable> expected, Runnable action, String message) {
        assertions++;
        try {
            action.run();
        } catch (Throwable t) {
            if (expected.isInstance(t)) {
                return;
            }
            throw new AssertionError("FAILED (" + message + "): expected " + expected.getSimpleName()
                    + " but got " + t.getClass().getSimpleName(), t);
        }
        throw new AssertionError("FAILED (" + message + "): expected " + expected.getSimpleName() + " but nothing was thrown");
    }
}
