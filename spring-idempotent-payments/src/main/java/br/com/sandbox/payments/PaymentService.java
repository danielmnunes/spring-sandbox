package br.com.sandbox.payments;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
class PaymentService {
    private final JdbcClient jdbc;
    private final long lockTimeoutMs;

    PaymentService(JdbcClient jdbc, @Value("${payments.lock-timeout-ms:5000}") long lockTimeoutMs) {
        if (lockTimeoutMs < 1) throw new IllegalArgumentException("lock timeout must be positive");
        this.jdbc = jdbc;
        this.lockTimeoutMs = lockTimeoutMs;
    }

    record Result(int status, String body, String location) {}

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Result create(String key, BigDecimal amount, String currency) {
        String normalized = amount.setScale(2).toPlainString();
        String hash = fingerprint(normalized + "|" + currency);
        UUID id = UUID.randomUUID();
        String location = "/payments/" + id;
        String body = body(id.toString(), normalized, currency, "CONFIRMED");
        jdbc.sql("SELECT set_config('lock_timeout', :timeout, true)")
                .param("timeout", lockTimeoutMs + "ms").query(String.class).single();
        int inserted = jdbc.sql("""
                INSERT INTO idempotency_keys
                    (idempotency_key, request_hash, payment_id, response_status, response_body, response_location)
                VALUES (:key, :hash, :id, 201, :body, :location)
                ON CONFLICT (idempotency_key) DO NOTHING
                """).param("key", key).param("hash", hash).param("id", id)
                .param("body", body).param("location", location).update();
        if (inserted == 0) {
            var saved = jdbc.sql("""
                    SELECT request_hash, response_status, response_body, response_location
                    FROM idempotency_keys WHERE idempotency_key = :key
                    """).param("key", key).query((rs, row) -> new Saved(
                            rs.getString(1), new Result(rs.getInt(2), rs.getString(3), rs.getString(4))))
                    .single();
            if (!saved.hash().equals(hash)) throw new PaymentConflictException();
            return saved.result();
        }
        jdbc.sql("INSERT INTO payments (id, amount, currency, status) VALUES (:id, :amount, :currency, 'CONFIRMED')")
                .param("id", id).param("amount", amount).param("currency", currency).update();
        return new Result(201, body, location);
    }

    @Transactional(readOnly = true)
    public String find(UUID id) {
        return jdbc.sql("SELECT id, amount, currency, status FROM payments WHERE id = :id")
                .param("id", id).query((rs, row) -> body(rs.getString(1), rs.getBigDecimal(2).toPlainString(),
                        rs.getString(3), rs.getString(4)))
                .optional().orElseThrow(PaymentNotFoundException::new);
    }

    private record Saved(String hash, Result result) {}

    private static String body(String id, String amount, String currency, String status) {
        return "{\"id\":\"" + id + "\",\"amount\":" + amount
                + ",\"currency\":\"" + currency + "\",\"status\":\"" + status + "\"}";
    }

    private static String fingerprint(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }
}

class PaymentConflictException extends RuntimeException {}
class PaymentNotFoundException extends RuntimeException {}
