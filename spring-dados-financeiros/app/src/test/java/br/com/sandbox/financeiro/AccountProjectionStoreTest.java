package br.com.sandbox.financeiro;

import io.kurrent.dbclient.Position;
import java.math.BigDecimal;
import java.util.UUID;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.transaction.support.TransactionTemplate;
import static org.junit.jupiter.api.Assertions.*;

class AccountProjectionStoreTest {
    AccountProjectionStore store;
    UUID account = UUID.randomUUID();
    @BeforeEach void setup() {
        var ds = new JdbcDataSource();
        ds.setURL("jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1");
        new ResourceDatabasePopulator(new ClassPathResource("schema.sql")).execute(ds);
        store = new AccountProjectionStore(new JdbcTemplate(ds), new TransactionTemplate(new DataSourceTransactionManager(ds)));
    }
    @Test void projectsEntriesAndIgnoresAlreadyProcessedEvents() {
        var credit = new AccountEvents.Recorded(UUID.randomUUID(), Entry.Type.CREDIT, new BigDecimal("100.10"), "Depósito", "2026-01-01T00:00:00Z");
        var debit = new AccountEvents.Recorded(UUID.randomUUID(), Entry.Type.DEBIT, new BigDecimal("25.35"), "Compra", "2026-01-01T00:00:01Z");
        store.apply(account, 0, new Position(10, 10), new AccountEvents.Opened("Maria"));
        store.apply(account, 1, new Position(20, 20), credit);
        store.apply(account, 1, new Position(20, 20), credit);
        store.apply(account, 2, new Position(30, 30), debit);
        assertEquals(new BigDecimal("74.75"), store.find(account).orElseThrow().balance());
        assertEquals(2, store.find(account).orElseThrow().revision());
        assertEquals(new Position(30, 30), store.checkpoint().orElseThrow());
    }
    @Test void leavesCheckpointUnchangedWhenEventIsOutOfOrder() {
        store.apply(account, 0, new Position(10, 10), new AccountEvents.Opened("Maria"));
        var entry = new AccountEvents.Recorded(UUID.randomUUID(), Entry.Type.CREDIT, BigDecimal.ONE, "Teste", "2026-01-01T00:00:00Z");
        assertThrows(IllegalStateException.class, () -> store.apply(account, 2, new Position(20, 20), entry));
        assertEquals(new Position(10, 10), store.checkpoint().orElseThrow());
        assertEquals(new BigDecimal("0.00"), store.find(account).orElseThrow().balance());
    }
}
