package br.com.sandbox.financeiro;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.kurrent.dbclient.*;
import java.io.IOException;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
class ProjectionSubscriber implements ApplicationRunner, org.springframework.beans.factory.DisposableBean {
    enum State { STARTING, CATCHING_UP, LIVE, FAILED, STOPPED }
    private static final Logger log = LoggerFactory.getLogger(ProjectionSubscriber.class);
    private static final String PREFIX = "financial-account-";
    private final AtomicReference<State> state = new AtomicReference<>(State.STARTING);
    private final KurrentDBClient client;
    private final AccountProjectionStore store;
    private final ObjectMapper mapper = new ObjectMapper();
    private volatile Subscription subscription;

    ProjectionSubscriber(KurrentDBClient client, AccountProjectionStore store) { this.client = client; this.store = store; }
    State state() { return state.get(); }

    @Override public void run(ApplicationArguments args) {
        state.set(State.CATCHING_UP);
        var options = SubscribeToAllOptions.get().filter(SubscriptionFilter.newBuilder().addStreamNamePrefix(PREFIX).build());
        store.checkpoint().ifPresentOrElse(options::fromPosition, options::fromStart);
        client.subscribeToAll(new SubscriptionListener() {
            @Override public void onEvent(Subscription sub, ResolvedEvent resolved) {
                if (state.get() == State.FAILED || state.get() == State.STOPPED) return;
                try {
                    var event = resolved.getOriginalEvent();
                    UUID id = UUID.fromString(event.getStreamId().substring(PREFIX.length()));
                    AccountEvents.Event payload = decode(event.getEventType(), event.getEventData());
                    Position position = resolved.getPosition().orElseThrow(() -> new IllegalStateException("Evento sem posição global"));
                    store.apply(id, event.getRevision(), position, payload);
                } catch (Exception e) {
                    state.set(State.FAILED);
                    log.error("Falha na projeção; reinicie a aplicação para retomar do último checkpoint", e);
                    sub.stop();
                }
            }
            @Override public void onCaughtUp(Subscription sub, Instant timestamp, Long revision, Position position) {
                state.compareAndSet(State.CATCHING_UP, State.LIVE);
            }
            @Override public void onFellBehind(Subscription sub, Instant timestamp, Long revision, Position position) {
                state.compareAndSet(State.LIVE, State.CATCHING_UP);
            }
            @Override public void onCancelled(Subscription sub, Throwable error) {
                if (state.get() != State.STOPPED) {
                    state.set(State.FAILED);
                    log.error("Assinatura encerrada; reinicie a aplicação para retomar do último checkpoint", error);
                }
            }
        }, options).whenComplete((sub, error) -> {
            if (error != null) { state.set(State.FAILED); log.error("Falha ao iniciar assinatura", error); }
            else { subscription = sub; if (state.get() == State.STOPPED || state.get() == State.FAILED) sub.stop(); }
        });
    }

    private AccountEvents.Event decode(String type, byte[] data) throws IOException {
        return switch (type) {
            case "account-opened" -> mapper.readValue(data, AccountEvents.Opened.class);
            case "entry-recorded" -> mapper.readValue(data, AccountEvents.Recorded.class);
            default -> throw new IllegalStateException("Tipo de evento desconhecido: " + type);
        };
    }
    @Override public void destroy() { state.set(State.STOPPED); if (subscription != null) subscription.stop(); }
}
