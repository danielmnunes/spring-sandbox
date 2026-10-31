package br.com.sandbox.eventstore;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class OrderTest {
    private final UUID id = UUID.randomUUID();
    private Order.Event event(String type, long revision, String description, Order.Status status) {
        return new Order.Event(UUID.randomUUID(), type, revision, new Order.Data(description, status, "2026-01-01T00:00:00Z"));
    }

    @Test void rebuildsCurrentStateFromOrderedEvents() {
        var order = Order.rebuild(id, List.of(event("order-created", 0, "Livro", Order.Status.CREATED),
                event("order-status-changed", 1, null, Order.Status.CONFIRMED),
                event("order-status-changed", 2, null, Order.Status.SHIPPED)));
        assertEquals("Livro", order.description());
        assertEquals(Order.Status.SHIPPED, order.status());
        assertEquals(2, order.revision());
    }

    @Test void rejectsInvalidTransitionsIncludingChangesAfterCancellation() {
        var created = Order.rebuild(id, List.of(event("order-created", 0, "Livro", Order.Status.CREATED)));
        assertThrows(IllegalArgumentException.class, () -> created.validateTransition(Order.Status.SHIPPED));
        assertDoesNotThrow(() -> created.validateTransition(Order.Status.CANCELLED));
        var cancelled = Order.rebuild(id, List.of(event("order-created", 0, "Livro", Order.Status.CREATED),
                event("order-status-changed", 1, null, Order.Status.CANCELLED)));
        assertThrows(IllegalArgumentException.class, () -> cancelled.validateTransition(Order.Status.CONFIRMED));
    }
}
