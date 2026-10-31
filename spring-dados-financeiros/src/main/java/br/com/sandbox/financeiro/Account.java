package br.com.sandbox.financeiro;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "accounts")
class Account {
    @Id
    private UUID id;
    @Column(nullable = false, length = 120)
    private String owner;

    protected Account() {}
    Account(String owner) { this.id = UUID.randomUUID(); this.owner = owner; }
    UUID id() { return id; }
    String owner() { return owner; }
}
