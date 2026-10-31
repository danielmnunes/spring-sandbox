package br.com.sandbox.oauth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class SecurityIntegrationTest {
    private static final String ISSUER = "http://issuer.test/realms/orders";
    private static final RSAKey KEY;
    private static final RSAKey OTHER_KEY;
    private static final HttpServer JWKS;
    static {
        try {
            KEY = new RSAKeyGenerator(2048).keyID("test").generate();
            OTHER_KEY = new RSAKeyGenerator(2048).keyID("test").generate();
            JWKS = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            JWKS.createContext("/keys", exchange -> {
                byte[] body = new JWKSet(KEY.toPublicJWK()).toString().getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, body.length);
                try (var stream = exchange.getResponseBody()) { stream.write(body); }
            });
            JWKS.start();
        } catch (Exception e) { throw new ExceptionInInitializerError(e); }
    }
    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.security.oauth2.resourceserver.jwt.issuer-uri", () -> ISSUER);
        registry.add("spring.security.oauth2.resourceserver.jwt.jwk-set-uri", () -> "http://127.0.0.1:" + JWKS.getAddress().getPort() + "/keys");
        registry.add("spring.security.oauth2.resourceserver.jwt.audiences", () -> "orders-api");
    }
    @AfterAll static void stop() { JWKS.stop(0); }
    @LocalServerPort int port;
    private final HttpClient client = HttpClient.newHttpClient();
    private String token(String scope, String issuer, String audience, Instant expiration, RSAKey key) throws Exception {
        var claims = new JWTClaimsSet.Builder().issuer(issuer).subject("demo").audience(audience)
                .issueTime(new Date()).expirationTime(Date.from(expiration)).claim("scope", scope).build();
        var jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID("test").build(), claims);
        jwt.sign(new RSASSASigner(key));
        return jwt.serialize();
    }
    private String token(String scope) throws Exception {
        return token(scope, ISSUER, "orders-api", Instant.now().plusSeconds(300), KEY);
    }
    private int request(String method, String token) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/orders"));
        if (token != null) request.header("Authorization", "Bearer " + token);
        if (method.equals("POST")) request.header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{\"item\":\"livro\"}"));
        else request.GET();
        return client.send(request.build(), HttpResponse.BodyHandlers.discarding()).statusCode();
    }
    @Test void scopesProtectEachOperation() throws Exception {
        assertEquals(200, request("GET", token("orders.read")));
        assertEquals(403, request("POST", token("orders.read")));
        assertEquals(200, request("POST", token("orders.write")));
        assertEquals(403, request("GET", token("orders.write")));
        assertEquals(401, request("GET", null));
        assertEquals(401, request("GET", "invalid"));
    }
    @Test void invalidClaimsAndSignatureAreRejected() throws Exception {
        var future = Instant.now().plusSeconds(300);
        assertEquals(401, request("GET", token("orders.read", ISSUER, "other-api", future, KEY)));
        assertEquals(401, request("GET", token("orders.read", "http://wrong-issuer", "orders-api", future, KEY)));
        assertEquals(401, request("GET", token("orders.read", ISSUER, "orders-api", Instant.now().minusSeconds(120), KEY)));
        assertEquals(401, request("GET", token("orders.read", ISSUER, "orders-api", future, OTHER_KEY)));
    }
}
