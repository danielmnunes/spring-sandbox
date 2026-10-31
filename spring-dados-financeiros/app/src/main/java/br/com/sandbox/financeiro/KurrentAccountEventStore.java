package br.com.sandbox.financeiro;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.kurrent.dbclient.AppendToStreamOptions;
import io.kurrent.dbclient.EventData;
import io.kurrent.dbclient.KurrentDBClient;
import io.kurrent.dbclient.ReadStreamOptions;
import io.kurrent.dbclient.StreamNotFoundException;
import io.kurrent.dbclient.StreamState;
import io.kurrent.dbclient.WrongExpectedVersionException;
import java.util.UUID;
import java.util.concurrent.CompletionException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Repository;
import org.springframework.web.server.ResponseStatusException;

@Repository
class KurrentAccountEventStore implements AccountEventStore {
    private final KurrentDBClient client;
    private final ObjectMapper mapper = new ObjectMapper();
    KurrentAccountEventStore(KurrentDBClient client) { this.client = client; }

    @Override public AccountEvents.History read(UUID id) {
        try {
            var result = client.readStream(stream(id), ReadStreamOptions.get().forwards().fromStart().maxCount(Long.MAX_VALUE)).join();
            var events = result.getEvents().stream().map(resolved -> {
                var event = resolved.getEvent();
                try {
                    return switch (event.getEventType()) {
                        case "account-opened" -> (AccountEvents.Event) mapper.readValue(event.getEventData(), AccountEvents.Opened.class);
                        case "entry-recorded" -> (AccountEvents.Event) mapper.readValue(event.getEventData(), AccountEvents.Recorded.class);
                        default -> throw new IllegalStateException("Tipo de evento desconhecido: " + event.getEventType());
                    };
                } catch (java.io.IOException e) { throw new IllegalStateException("Evento inválido", e); }
            }).toList();
            return new AccountEvents.History(events, result.getLastStreamPosition());
        } catch (CompletionException e) {
            if (e.getCause() instanceof StreamNotFoundException)
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Conta não encontrada");
            throw e;
        }
    }

    @Override public void open(UUID id, AccountEvents.Opened event) { write(id, StreamState.noStream(), "account-opened", event); }
    @Override public void append(UUID id, long revision, AccountEvents.Recorded event) {
        write(id, StreamState.streamRevision(revision), "entry-recorded", event);
    }

    private void write(UUID id, StreamState expected, String type, AccountEvents.Event event) {
        try {
            var data = EventData.builderAsJson(UUID.randomUUID(), type, mapper.writeValueAsBytes(event)).build();
            client.appendToStream(stream(id), AppendToStreamOptions.get().streamState(expected), data).join();
        } catch (CompletionException e) {
            if (e.getCause() instanceof WrongExpectedVersionException)
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Conta alterada por outra requisição; consulte e tente novamente");
            throw e;
        } catch (JsonProcessingException e) { throw new IllegalStateException("Falha ao serializar evento", e); }
    }

    private String stream(UUID id) { return "financial-account-" + id; }
}
