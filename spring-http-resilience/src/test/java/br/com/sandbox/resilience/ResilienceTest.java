package br.com.sandbox.resilience;

import static org.junit.jupiter.api.Assertions.*;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT,
        properties = {"server.port=18765", "lab.downstream-url=http://localhost:18765/simulator/resource", "lab.timeout-ms=250", "lab.backoff-ms=1", "lab.open-ms=300"})
class ResilienceTest {
    @LocalServerPort int port;
    HttpClient http = HttpClient.newHttpClient();
    HttpResponse<String> request(String path, String body) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).timeout(Duration.ofSeconds(5));
        if (body == null) builder.GET();
        else builder.header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body));
        return http.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }
    void scenario(int failures, int delay) throws Exception {
        assertEquals(200, request("/simulator/scenario", "{\"failures\":" + failures + ",\"delayMs\":" + delay + "}").statusCode());
    }
    @Test void scenariosThroughRealHttp() throws Exception {
        scenario(2, 0);
        assertEquals(200, request("/resource", null).statusCode());
        assertTrue(request("/simulator/stats", null).body().contains("\"calls\":3"));
        scenario(20, 0);
        assertEquals(503, request("/resource", null).statusCode());
        assertTrue(request("/simulator/stats", null).body().contains("\"calls\":3"));
        assertEquals(503, request("/resource", null).statusCode());
        assertEquals(503, request("/resource", null).statusCode());
        assertTrue(request("/simulator/stats", null).body().contains("\"calls\":6"));
        assertTrue(request("/actuator/metrics/lab.circuit.state?tag=state:OPEN", null).body().contains("1.0"));
        scenario(0, 0);
        Thread.sleep(350);
        assertEquals(200, request("/resource", null).statusCode());
        assertTrue(request("/actuator/metrics/lab.circuit.state?tag=state:CLOSED", null).body().contains("1.0"));
        scenario(0, 700);
        assertEquals(503, request("/resource", null).statusCode());
        assertTrue(request("/simulator/stats", null).body().contains("\"calls\":3"));
    }
    @Test void circuitAllowsOnlyOneProbeAndIgnoresStaleCompletions() {
        AtomicLong clock = new AtomicLong();
        Circuit c = new Circuit(Duration.ofNanos(10), clock::get);
        long first = c.acquire(), stale = c.acquire();
        c.failure(first); c.failure(c.acquire());
        assertEquals(Circuit.State.OPEN, c.state());
        c.success(stale);
        clock.set(10);
        long probe = c.acquire();
        assertEquals(-1, c.acquire());
        c.success(probe);
        assertEquals(Circuit.State.CLOSED, c.state());
    }
}
