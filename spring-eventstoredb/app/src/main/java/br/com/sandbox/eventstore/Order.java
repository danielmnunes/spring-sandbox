package br.com.sandbox.eventstore;

import java.util.List;
import java.util.UUID;

record Order(UUID id, String description, Status status, long revision) {
    enum Status { CREATED, CONFIRMED, SHIPPED, CANCELLED }

    record Data(String description, Status status, String occurredAt) {}
    record Event(UUID eventId, String type, long revision, Data data) {}

    static Order rebuild(UUID id, List<Event> events) {
        if (events.isEmpty() || !events.getFirst().type().equals("order-created")) {
            throw new IllegalStateException("Histórico de pedido inválido");
        }
        Event created = events.getFirst();
        Order order = new Order(id, created.data().description(), Status.CREATED, created.revision());
        for (Event event : events.subList(1, events.size())) {
            if (!event.type().equals("order-status-changed")) {
                throw new IllegalStateException("Tipo de evento desconhecido: " + event.type());
            }
            order.validateTransition(event.data().status());
            order = new Order(id, order.description(), event.data().status(), event.revision());
        }
        return order;
    }

    void validateTransition(Status next) {
        boolean valid = next != null && switch (status) {
            case CREATED -> next == Status.CONFIRMED || next == Status.CANCELLED;
            case CONFIRMED -> next == Status.SHIPPED || next == Status.CANCELLED;
            case SHIPPED, CANCELLED -> false;
        };
        if (!valid) throw new IllegalArgumentException("Transição inválida de " + status + " para " + next);
    }
}
