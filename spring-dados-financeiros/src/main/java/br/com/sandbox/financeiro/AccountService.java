package br.com.sandbox.financeiro;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
class AccountService {
    record AccountView(UUID id, String owner, String currency, BigDecimal balance) {}
    record EntryView(UUID id, Entry.Type type, BigDecimal amount, String description, java.time.Instant createdAt) {}
    private final AccountRepository accounts;
    private final EntryRepository entries;
    AccountService(AccountRepository accounts, EntryRepository entries) { this.accounts = accounts; this.entries = entries; }

    @Transactional
    AccountView create(String owner) {
        Account account = accounts.save(new Account(owner.strip()));
        return new AccountView(account.id(), account.owner(), "BRL", BigDecimal.ZERO.setScale(2));
    }

    @Transactional(readOnly = true)
    AccountView get(UUID id) {
        Account account = find(id);
        return new AccountView(id, account.owner(), "BRL", entries.balance(id).setScale(2));
    }

    @Transactional
    EntryView add(UUID id, Entry.Type type, BigDecimal amount, String description) {
        Account account = find(id);
        Entry entry = entries.save(new Entry(account, type, amount.setScale(2), description.strip()));
        return view(entry);
    }

    @Transactional(readOnly = true)
    List<EntryView> list(UUID id) {
        find(id);
        return entries.findByAccountIdOrderByCreatedAtAscIdAsc(id).stream().map(this::view).toList();
    }

    private Account find(UUID id) {
        return accounts.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Conta não encontrada"));
    }
    private EntryView view(Entry e) { return new EntryView(e.id(), e.type(), e.amount(), e.description(), e.createdAt()); }
}
