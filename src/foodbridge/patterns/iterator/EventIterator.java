package foodbridge.patterns.iterator;

import foodbridge.models.operations.Event;

// Iterator pattern - Iterator

public interface EventIterator {

    boolean hasNext();
    Event next();
}
