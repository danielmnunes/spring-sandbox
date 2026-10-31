package br.com.sandbox.financeiro;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
class AccountService {
    record AccountView(UUID id, String owner, String currency, BigDecimal balance) {}
    record EntryView(UUID id, Entry.Type type, BigDecimal amount, String description, Instant createdAt) {}
    private final AccountEventStore store;
    AccountService(AccountEventStore store) { this.store = store; }

    AccountView create(String owner) {
        UUID id = UUID.randomUUID();
        var event = new AccountEvents.Opened(owner.strip());
        store.open(id, event);
        return AccountEvents.account(id, List.of(event));
    }

    AccountView get(UUID id) { return AccountEvents.account(id, store.read(id).events()); }

    EntryView add(UUID id, Entry.Type type, BigDecimal amount, String description) {
        var history = store.read(id);
        AccountEvents.account(id, history.events());
        var event = new AccountEvents.Recorded(UUID.randomUUID(), type, amount.setScale(2), description.strip(), Instant.now().toString());
        store.append(id, history.revision(), event);
        return AccountEvents.entries(List.of(event)).getFirst();
    }

    List<EntryView> list(UUID id) {
        var history = store.read(id);
        AccountEvents.account(id, history.events());
        return AccountEvents.entries(history.events());
    }
}
