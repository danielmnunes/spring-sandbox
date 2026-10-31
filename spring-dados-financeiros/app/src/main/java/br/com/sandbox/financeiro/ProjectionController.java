package br.com.sandbox.financeiro;

import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/projections/accounts")
class ProjectionController {
    private final AccountProjectionStore store;
    private final ProjectionSubscriber subscriber;
    ProjectionController(AccountProjectionStore store, ProjectionSubscriber subscriber) { this.store = store; this.subscriber = subscriber; }

    @GetMapping("/status")
    Map<String, String> status() { return Map.of("status", subscriber.state().name()); }

    @GetMapping("/{id}")
    AccountProjectionStore.Projection get(@PathVariable UUID id) {
        if (subscriber.state() != ProjectionSubscriber.State.LIVE)
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Projeção indisponível ou em reconstrução");
        return store.find(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Conta ainda não projetada ou inexistente"));
    }
}
