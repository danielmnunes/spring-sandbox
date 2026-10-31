package br.com.sandbox.resilience;

import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
class Endpoints {
    private final ResilientClient client;
    private int remainingFailures;
    private long delayMs;
    private int calls;
    Endpoints(ResilientClient client) { this.client = client; }

    @GetMapping("/resource")
    String resource() { return client.get(); }

    @ExceptionHandler({ResilientClient.Unavailable.class, ResilientClient.NonRetryable.class})
    ResponseEntity<Map<String, String>> unavailable(RuntimeException e) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of("error", e.getMessage()));
    }

    record Scenario(int failures, long delayMs) { }
    @PostMapping("/simulator/scenario")
    synchronized ResponseEntity<?> scenario(@RequestBody Scenario scenario) {
        if (scenario.failures() < 0 || scenario.delayMs() < 0 || scenario.delayMs() > 10000)
            return ResponseEntity.badRequest().body(Map.of("error", "valores inválidos"));
        remainingFailures = scenario.failures(); delayMs = scenario.delayMs(); calls = 0;
        return ResponseEntity.ok(Map.of("failures", remainingFailures, "delayMs", delayMs));
    }
    @GetMapping("/simulator/stats")
    synchronized Map<String, Integer> stats() { return Map.of("calls", calls, "remainingFailures", remainingFailures); }
    @GetMapping("/simulator/resource")
    ResponseEntity<String> simulated() throws InterruptedException {
        boolean fail; long delay;
        synchronized (this) {
            calls++; fail = remainingFailures > 0;
            if (fail) remainingFailures--;
            delay = delayMs;
        }
        Thread.sleep(delay);
        return fail ? ResponseEntity.status(503).body("falha simulada") : ResponseEntity.ok("resposta da dependência");
    }
}
