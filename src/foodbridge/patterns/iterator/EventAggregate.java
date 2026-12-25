package foodbridge.patterns.iterator;

// Iterator pattern - Aggregate
/**
 * Collection abstraction that exposes uniform EventIterator factories without
 * revealing whether events are backed by Event rows, EventRegistration rows, or another source.
 */
public interface EventAggregate {

    //create iterator over all events in the sys.
    EventIterator createIterator();
    //iterator over upcoming events only
    EventIterator createUpcomingIterator();
}
