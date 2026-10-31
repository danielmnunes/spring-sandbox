package br.com.sandbox.financeiro;

import java.util.UUID;

interface AccountEventStore {
    AccountEvents.History read(UUID accountId);
    void open(UUID accountId, AccountEvents.Opened event);
    void append(UUID accountId, long expectedRevision, AccountEvents.Recorded event);
}
