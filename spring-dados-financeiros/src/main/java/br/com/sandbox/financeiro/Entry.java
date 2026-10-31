package br.com.sandbox.financeiro;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "entries")
class Entry {
    enum Type { CREDIT, DEBIT }
    @Id
    private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id", nullable = false)
    private Account account;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Type type;
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;
    @Column(nullable = false, length = 200)
    private String description;
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected Entry() {}
    Entry(Account account, Type type, BigDecimal amount, String description) {
        this.id = UUID.randomUUID(); this.account = account; this.type = type;
        this.amount = amount; this.description = description; this.createdAt = Instant.now();
    }
    UUID id() { return id; }
    Type type() { return type; }
    BigDecimal amount() { return amount; }
    String description() { return description; }
    Instant createdAt() { return createdAt; }
}
