package br.com.sandbox.eventstore;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.kurrent.dbclient.AppendToStreamOptions;
import io.kurrent.dbclient.EventData;
import io.kurrent.dbclient.KurrentDBClient;
import io.kurrent.dbclient.ReadStreamOptions;
import io.kurrent.dbclient.StreamNotFoundException;
import io.kurrent.dbclient.StreamState;
import io.kurrent.dbclient.WrongExpectedVersionException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletionException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
class OrderService {
    private final KurrentDBClient client;
    private final ObjectMapper mapper = new ObjectMapper();

    OrderService(KurrentDBClient client) { this.client = client; }

    Order create(String description) {
        UUID id = UUID.randomUUID();
        append(id, StreamState.noStream(), "order-created", new Order.Data(description, Order.Status.CREATED, Instant.now().toString()));
        return get(id);
    }

    Order changeStatus(UUID id, Order.Status next) {
        Order order = get(id);
        try { order.validateTransition(next); }
        catch (IllegalArgumentException e) { throw new ResponseStatusException(HttpStatus.CONFLICT, e.getMessage()); }
        append(id, StreamState.streamRevision(order.revision()), "order-status-changed",
                new Order.Data(null, next, Instant.now().toString()));
        return get(id);
    }

    Order get(UUID id) { return Order.rebuild(id, history(id)); }

    List<Order.Event> history(UUID id) {
        try {
            return client.readStream(stream(id), ReadStreamOptions.get().forwards().fromStart().maxCount(Long.MAX_VALUE))
                    .join().getEvents().stream().map(resolved -> {
                        var event = resolved.getEvent();
                        try {
                            return new Order.Event(event.getEventId(), event.getEventType(), event.getRevision(),
                                    mapper.readValue(event.getEventData(), Order.Data.class));
                        } catch (Exception e) { throw new IllegalStateException("Evento inválido", e); }
                    }).toList();
        } catch (CompletionException e) {
            if (e.getCause() instanceof StreamNotFoundException)
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Pedido não encontrado");
            throw e;
        }
    }

    private void append(UUID id, StreamState expected, String type, Order.Data data) {
        try {
            byte[] json = mapper.writeValueAsBytes(data);
            var event = EventData.builderAsJson(UUID.randomUUID(), type, json).build();
            client.appendToStream(stream(id), AppendToStreamOptions.get().streamState(expected), event).join();
        } catch (CompletionException e) {
            if (e.getCause() instanceof WrongExpectedVersionException)
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Pedido foi alterado por outra requisição; consulte e tente novamente");
            throw e;
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new IllegalStateException("Não foi possível serializar o evento", e);
        }
    }

    private String stream(UUID id) { return "order-" + id; }
}
