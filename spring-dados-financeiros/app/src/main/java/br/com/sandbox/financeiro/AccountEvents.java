package br.com.sandbox.financeiro;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

final class AccountEvents {
    private AccountEvents() {}
    sealed interface Event permits Opened, Recorded {}
    record Opened(String owner) implements Event {}
    record Recorded(UUID id, Entry.Type type, BigDecimal amount, String description, String createdAt) implements Event {}
    record History(List<Event> events, long revision) {}

    static AccountService.AccountView account(UUID id, List<Event> events) {
        if (events.isEmpty() || !(events.getFirst() instanceof Opened opened))
            throw new IllegalStateException("Histórico de conta inválido");
        BigDecimal balance = BigDecimal.ZERO.setScale(2);
        for (Event event : events.subList(1, events.size())) {
            if (!(event instanceof Recorded entry)) throw new IllegalStateException("Evento de conta inesperado");
            balance = entry.type() == Entry.Type.CREDIT ? balance.add(entry.amount()) : balance.subtract(entry.amount());
        }
        return new AccountService.AccountView(id, opened.owner(), "BRL", balance.setScale(2));
    }

    static List<AccountService.EntryView> entries(List<Event> events) {
        return events.stream().filter(Recorded.class::isInstance).map(Recorded.class::cast)
                .map(e -> new AccountService.EntryView(e.id(), e.type(), e.amount(), e.description(), Instant.parse(e.createdAt())))
                .toList();
    }
}
