package br.com.sandbox.financeiro;

import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class AccountServiceTest {
    @Autowired AccountService service;

    @Test void calculatesBalanceFromCreditsAndDebitsWithoutFloatingPointErrors() {
        var account = service.create("Maria");
        service.add(account.id(), Entry.Type.CREDIT, new BigDecimal("100.10"), "Depósito");
        service.add(account.id(), Entry.Type.DEBIT, new BigDecimal("25.35"), "Compra");
        assertEquals(new BigDecimal("74.75"), service.get(account.id()).balance());
        assertEquals(2, service.list(account.id()).size());
    }

    @Test void reportsMissingAccount() {
        var exception = assertThrows(ResponseStatusException.class, () -> service.get(UUID.randomUUID()));
        assertEquals(404, exception.getStatusCode().value());
    }
}
