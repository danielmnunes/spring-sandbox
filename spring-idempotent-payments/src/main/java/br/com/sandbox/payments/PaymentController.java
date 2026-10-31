package br.com.sandbox.payments;

import java.math.BigDecimal;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.core.JsonToken;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.cfg.JsonNodeFeature;
import tools.jackson.databind.json.JsonMapper;

@RestController
class PaymentController {
    private static final BigDecimal MAX = new BigDecimal("999999999999.99");
    private static final JsonMapper JSON = JsonMapper.builder()
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .enable(JsonNodeFeature.USE_BIG_DECIMAL_FOR_FLOATS)
            .disable(JsonNodeFeature.STRIP_TRAILING_BIGDECIMAL_ZEROES).build();
    private final PaymentService payments;

    PaymentController(PaymentService payments) { this.payments = payments; }

    @PostMapping(path = "/payments", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<String> create(@RequestHeader(value = "Idempotency-Key", required = false) String key,
                                  @RequestBody String body) {
        if (key == null || !key.matches("[\\x21-\\x7e]{1,255}")) throw new InvalidPaymentException();
        JsonNode node;
        try { node = JSON.readTree(body); } catch (RuntimeException ex) { throw new InvalidPaymentException(); }
        if (node == null || !node.isObject() || node.size() != 2 || !node.has("amount") || !node.has("currency")
                || !node.get("amount").isNumber() || !node.get("currency").isString()
                || !node.get("currency").asString().equals("BRL")) throw new InvalidPaymentException();
        BigDecimal amount = node.get("amount").decimalValue();
        if (amount.scale() > 2 || fractionalDigits(body) > 2 || amount.signum() <= 0 || amount.compareTo(MAX) > 0) throw new InvalidPaymentException();
        PaymentService.Result result = payments.create(key, amount, "BRL");
        return ResponseEntity.status(result.status()).location(URI.create(result.location()))
                .contentType(MediaType.APPLICATION_JSON).body(result.body());
    }

    @GetMapping(path = "/payments/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<String> get(@PathVariable UUID id) {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON).body(payments.find(id));
    }

    private int fractionalDigits(String body) {
        try (var parser = JSON.createParser(body)) {
            while (parser.nextToken() != null) {
                if ((parser.currentToken() == JsonToken.VALUE_NUMBER_INT || parser.currentToken() == JsonToken.VALUE_NUMBER_FLOAT)
                        && "amount".equals(parser.currentName())) {
                    String number = parser.getText().split("[eE]", 2)[0];
                    int dot = number.indexOf('.');
                    return dot < 0 ? 0 : number.length() - dot - 1;
                }
            }
            throw new InvalidPaymentException();
        }
    }
}

class InvalidPaymentException extends RuntimeException {}
