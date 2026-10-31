package br.com.sandbox.resilience;

import io.micrometer.core.instrument.MeterRegistry;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
class ResilientClient {
    private final HttpClient http;
    private final URI uri;
    private final int attempts;
    private final long backoff;
    private final Duration timeout;
    private final Circuit circuit;
    private final MeterRegistry metrics;

    ResilientClient(@Value("${lab.downstream-url}") URI uri, @Value("${lab.timeout-ms}") long timeoutMs,
                    @Value("${lab.attempts}") int attempts, @Value("${lab.backoff-ms}") long backoff,
                    @Value("${lab.open-ms}") long openMs, MeterRegistry metrics) {
        if (timeoutMs <= 0 || attempts < 1 || attempts > 10 || backoff < 0 || backoff > 10000)
            throw new IllegalArgumentException("Invalid timeout, attempts or backoff");
        this.uri = uri; this.attempts = attempts; this.backoff = backoff;
        this.timeout = Duration.ofMillis(timeoutMs); this.metrics = metrics;
        this.http = HttpClient.newBuilder().connectTimeout(timeout).build();
        this.circuit = new Circuit(Duration.ofMillis(openMs), System::nanoTime);
        for (Circuit.State state : Circuit.State.values()) {
            metrics.gauge("lab.circuit.state", java.util.List.of(io.micrometer.core.instrument.Tag.of("state", state.name())),
                    circuit, c -> c.state() == state ? 1 : 0);
        }
    }
    String get() {
        long token = circuit.acquire();
        if (token < 0) { metrics.counter("lab.circuit.rejected").increment(); throw new Unavailable("circuito aberto"); }
        try {
            String result = attempt();
            circuit.success(token);
            return result;
        } catch (Unavailable e) {
            circuit.failure(token);
            throw e;
        } catch (RuntimeException e) {
            // Mesmo uma falha inesperada precisa liberar o probe de HALF_OPEN.
            circuit.failure(token);
            throw e;
        }
    }
    private String attempt() {
        for (int n = 1; n <= attempts; n++) {
            metrics.counter("lab.http.attempts").increment();
            try {
                HttpRequest request = HttpRequest.newBuilder(uri).timeout(timeout).GET().build();
                var pending = http.sendAsync(request, HttpResponse.BodyHandlers.ofString());
                HttpResponse<String> response;
                try {
                    response = pending.get(timeout.toNanos(), TimeUnit.NANOSECONDS);
                } catch (TimeoutException e) {
                    pending.cancel(true);
                    throw new java.net.http.HttpTimeoutException("timeout na resposta completa");
                } catch (InterruptedException e) {
                    pending.cancel(true);
                    throw e;
                } catch (ExecutionException e) {
                    if (e.getCause() instanceof IOException) throw (IOException) e.getCause();
                    throw new IllegalStateException("falha inesperada na chamada HTTP", e.getCause());
                }
                if (response.statusCode() >= 200 && response.statusCode() < 300) return response.body();
                if (response.statusCode() < 500) throw new NonRetryable("dependência retornou " + response.statusCode());
            } catch (IOException e) {
                // Falha de conexão ou timeout: a leitura pode ser repetida.
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new Unavailable("interrompido");
            }
            if (n < attempts) {
                long cap = Math.min(10000, backoff * (1L << (n - 1)));
                try { Thread.sleep(cap == 0 ? 0 : ThreadLocalRandom.current().nextLong(cap + 1)); }
                catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new Unavailable("interrompido"); }
            }
        }
        throw new Unavailable("tentativas esgotadas");
    }
    static class Unavailable extends RuntimeException { Unavailable(String message) { super(message); } }
    static class NonRetryable extends RuntimeException { NonRetryable(String message) { super(message); } }
}
