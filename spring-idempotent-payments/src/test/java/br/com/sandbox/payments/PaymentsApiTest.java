package br.com.sandbox.payments;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.UUID;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.CountDownLatch;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;

import static org.assertj.core.api.Assertions.assertThat;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "payments.lock-timeout-ms=1000")
class PaymentsApiTest {
    @LocalServerPort int port;
    @Autowired DataSource dataSource;
    private final HttpClient client = HttpClient.newHttpClient();

    @Test
    void createsPaymentAndReplaysOriginalResponse() throws Exception {
        String key = UUID.randomUUID().toString();
        var first = post(key, "{\"amount\":10.5,\"currency\":\"BRL\"}");
        var second = post(key, "{\"currency\":\"BRL\",\"amount\":10.50}");
        assertThat(first.statusCode()).isEqualTo(201);
        assertThat(second.statusCode()).isEqualTo(201);
        assertThat(second.body()).isEqualTo(first.body());
        assertThat(second.headers().firstValue("Location")).isEqualTo(first.headers().firstValue("Location"));
    }

    @Test
    void rejectsInvalidInputWithoutConsumingKey() throws Exception {
        String key = UUID.randomUUID().toString();
        for (String body : List.of(
                "{\"amount\":10.500,\"currency\":\"BRL\"}",
                "{\"amount\":1.000e2,\"currency\":\"BRL\"}",
                "{\"amount\":1e-3,\"currency\":\"BRL\"}",
                "{\"amount\":\"10.50\",\"currency\":\"BRL\"}",
                "{\"amount\":0,\"currency\":\"BRL\"}",
                "{\"amount\":1000000000000,\"currency\":\"BRL\"}",
                "{\"amount\":10,\"currency\":\"USD\"}",
                "{\"amount\":10,\"currency\":\"BRL\",\"extra\":1}",
                "{\"amount\":10,\"amount\":11,\"currency\":\"BRL\"}")) {
            var response = post(key, body);
            assertThat(response.statusCode()).as(body).isEqualTo(400);
            assertThat(response.headers().firstValue("Content-Type").orElseThrow()).startsWith("application/problem+json");
        }
        assertThat(post(key, "{\"amount\":10,\"currency\":\"BRL\"}").statusCode()).isEqualTo(201);
        assertThat(post("bad key", "{\"amount\":10,\"currency\":\"BRL\"}").statusCode()).isEqualTo(400);
    }

    @Test
    void conflictingKeyReturnsConflictAndPaymentCanBeRead() throws Exception {
        String key = UUID.randomUUID().toString();
        var first = post(key, "{\"amount\":10.5,\"currency\":\"BRL\"}");
        var conflict = post(key, "{\"amount\":11,\"currency\":\"BRL\"}");
        assertThat(conflict.statusCode()).isEqualTo(409);
        var get = HttpRequest.newBuilder(URI.create("http://localhost:" + port + first.headers().firstValue("Location").orElseThrow())).GET().build();
        assertThat(client.send(get, HttpResponse.BodyHandlers.ofString()).body()).isEqualTo(first.body());
    }

    @Test
    void simultaneousEqualRequestsProduceOnePayment() throws Exception {
        String key = UUID.randomUUID().toString();
        try (var executor = Executors.newFixedThreadPool(2)) {
            var start = new CountDownLatch(1);
            var a = executor.submit(() -> { start.await(); return post(key, "{\"amount\":10.50,\"currency\":\"BRL\"}"); });
            var b = executor.submit(() -> { start.await(); return post(key, "{\"amount\":10.5,\"currency\":\"BRL\"}"); });
            start.countDown();
            var first = a.get(); var second = b.get();
            assertThat(first.statusCode()).isEqualTo(201);
            assertThat(second.statusCode()).isEqualTo(201);
            assertThat(first.body()).isEqualTo(second.body());
            try (var connection = dataSource.getConnection(); var statement = connection.prepareStatement(
                    "SELECT count(*) FROM payments p JOIN idempotency_keys k ON p.id=k.payment_id WHERE k.idempotency_key=?")) {
                statement.setString(1, key);
                try (var rows = statement.executeQuery()) { rows.next(); assertThat(rows.getInt(1)).isEqualTo(1); }
            }
        }
    }

    @Test
    void simultaneousDifferentRequestsProduceConflict() throws Exception {
        String key = UUID.randomUUID().toString();
        try (var executor = Executors.newFixedThreadPool(2)) {
            var start = new CountDownLatch(1);
            var a = executor.submit(() -> { start.await(); return post(key, "{\"amount\":10,\"currency\":\"BRL\"}"); });
            var b = executor.submit(() -> { start.await(); return post(key, "{\"amount\":20,\"currency\":\"BRL\"}"); });
            start.countDown();
            assertThat(List.of(a.get().statusCode(), b.get().statusCode())).containsExactlyInAnyOrder(201, 409);
        }
    }

    @Test
    void failureBeforeCommitRollsBackBothRecords() throws Exception {
        String key = UUID.randomUUID().toString();
        try (var connection = dataSource.getConnection(); var statement = connection.createStatement()) {
            statement.execute("CREATE FUNCTION fail_test_payment() RETURNS trigger LANGUAGE plpgsql AS $$ BEGIN RAISE EXCEPTION 'test failure'; END $$");
            statement.execute("CREATE TRIGGER fail_test_payment BEFORE INSERT ON payments FOR EACH ROW EXECUTE FUNCTION fail_test_payment()");
            int paymentsBefore;
            try (var rows = statement.executeQuery("SELECT count(*) FROM payments")) { rows.next(); paymentsBefore = rows.getInt(1); }
            try {
                assertThat(post(key, "{\"amount\":10,\"currency\":\"BRL\"}").statusCode()).isEqualTo(500);
                try (var query = connection.prepareStatement("SELECT count(*) FROM idempotency_keys WHERE idempotency_key=?")) {
                    query.setString(1, key);
                    try (var rows = query.executeQuery()) { rows.next(); assertThat(rows.getInt(1)).isZero(); }
                }
                try (var rows = statement.executeQuery("SELECT count(*) FROM payments")) { rows.next(); assertThat(rows.getInt(1)).isEqualTo(paymentsBefore); }
            } finally {
                statement.execute("DROP TRIGGER fail_test_payment ON payments");
                statement.execute("DROP FUNCTION fail_test_payment()");
            }
        }
        assertThat(post(key, "{\"amount\":10,\"currency\":\"BRL\"}").statusCode()).isEqualTo(201);
    }

    @Test
    void competingRequestWaitsForCommitAndReplaysStoredResult() throws Exception {
        String key = UUID.randomUUID().toString();
        UUID id = UUID.randomUUID();
        String body = "{\"id\":\"" + id + "\",\"amount\":10.00,\"currency\":\"BRL\",\"status\":\"CONFIRMED\"}";
        String hash = java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
                .digest("10.00|BRL".getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        try (var connection = dataSource.getConnection(); var executor = Executors.newSingleThreadExecutor()) {
            connection.setAutoCommit(false);
            try (var payment = connection.prepareStatement("INSERT INTO payments VALUES (?, 10, 'BRL', 'CONFIRMED')");
                 var reservation = connection.prepareStatement("INSERT INTO idempotency_keys VALUES (?, ?, ?, 201, ?, ?)");
                 var observer = dataSource.getConnection()) {
                payment.setObject(1, id); payment.executeUpdate();
                reservation.setString(1, key); reservation.setString(2, hash); reservation.setObject(3, id);
                reservation.setString(4, body); reservation.setString(5, "/payments/" + id); reservation.executeUpdate();
                var request = executor.submit(() -> post(key, "{\"amount\":10,\"currency\":\"BRL\"}"));
                boolean waiting = false;
                long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.MILLISECONDS.toNanos(900);
                while (System.nanoTime() < deadline && !waiting) {
                    try (var query = observer.createStatement(); var rows = query.executeQuery(
                            "SELECT EXISTS (SELECT 1 FROM pg_stat_activity WHERE wait_event_type = 'Lock' AND query LIKE 'INSERT INTO idempotency_keys%')")) {
                        rows.next(); waiting = rows.getBoolean(1);
                    }
                    if (!waiting) Thread.sleep(10);
                }
                assertThat(waiting).as("a segunda transação aguarda a primeira").isTrue();
                connection.commit();
                var response = request.get();
                assertThat(response.statusCode()).isEqualTo(201);
                assertThat(response.body()).isEqualTo(body);
            } finally { connection.rollback(); }
        }
    }

    @Test
    void lockTimeoutReturnsRetryAfter() throws Exception {
        String key = UUID.randomUUID().toString();
        try (var connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try (var query = connection.prepareStatement("INSERT INTO idempotency_keys VALUES (?, ?, ?, 201, '{}', '/payments/test')")) {
                query.setString(1, key); query.setString(2, "a".repeat(64)); query.setObject(3, UUID.randomUUID()); query.executeUpdate();
                var response = post(key, "{\"amount\":10,\"currency\":\"BRL\"}");
                assertThat(response.statusCode()).isEqualTo(503);
                assertThat(response.headers().firstValue("Retry-After")).contains("1");
            } finally { connection.rollback(); }
        }
        assertThat(post(key, "{\"amount\":10,\"currency\":\"BRL\"}").statusCode()).isEqualTo(201);
    }

    private HttpResponse<String> post(String key, String body) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/payments"))
                .header("Content-Type", "application/json").header("Idempotency-Key", key)
                .POST(HttpRequest.BodyPublishers.ofString(body)).build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
