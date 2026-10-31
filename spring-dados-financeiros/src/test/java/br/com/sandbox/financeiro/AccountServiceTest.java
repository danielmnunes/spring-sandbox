package br.com.sandbox.financeiro;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;

class AccountServiceTest {
    static class MemoryStore implements AccountEventStore {
        final HashMap<UUID, ArrayList<AccountEvents.Event>> streams = new HashMap<>();
        public AccountEvents.History read(UUID id) {
            var events = streams.get(id);
            if (events == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
            return new AccountEvents.History(java.util.List.copyOf(events), events.size() - 1);
        }
        public void open(UUID id, AccountEvents.Opened event) { streams.put(id, new ArrayList<>(java.util.List.of(event))); }
        public void append(UUID id, long revision, AccountEvents.Recorded event) {
            var events = streams.get(id);
            if (events.size() - 1 != revision) throw new ResponseStatusException(HttpStatus.CONFLICT);
            events.add(event);
        }
    }
    @Test void reconstructsBalanceAndPreservesEntryOrder() {
        var service = new AccountService(new MemoryStore());
        var account = service.create("Maria");
        service.add(account.id(), Entry.Type.CREDIT, new BigDecimal("100.10"), "Depósito");
        service.add(account.id(), Entry.Type.DEBIT, new BigDecimal("25.35"), "Compra");
        assertEquals(new BigDecimal("74.75"), service.get(account.id()).balance());
        assertEquals(java.util.List.of("Depósito", "Compra"), service.list(account.id()).stream().map(AccountService.EntryView::description).toList());
    }
    @Test void reportsMissingAccount() {
        var service = new AccountService(new MemoryStore());
        var error = assertThrows(ResponseStatusException.class, () -> service.get(UUID.randomUUID()));
        assertEquals(404, error.getStatusCode().value());
    }
    @Test void preservesMoneyAndTimestampWhenSerializingEvent() throws Exception {
        var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
        var original = new AccountEvents.Recorded(UUID.randomUUID(), Entry.Type.DEBIT,
                new BigDecimal("10.20"), "Compra", "2026-10-31T12:00:00Z");
        var restored = mapper.readValue(mapper.writeValueAsBytes(original), AccountEvents.Recorded.class);
        assertEquals(original, restored);
    }
}
