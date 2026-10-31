package br.com.sandbox.gateway;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.micrometer.tracing.test.autoconfigure.AutoConfigureTracing;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "management.tracing.export.otlp.enabled=false")
@AutoConfigureTracing
class PropagacaoTest {
    static final AtomicReference<String> traceparent = new AtomicReference<>();
    static final HttpServer servidor = criarServidor();
    @LocalServerPort int porta;

    static HttpServer criarServidor() {
        try {
            var server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            server.createContext("/catalogo", exchange -> {
                traceparent.set(exchange.getRequestHeaders().getFirst("traceparent"));
                byte[] body = "ok".getBytes(StandardCharsets.UTF_8);
                int status = exchange.getRequestURI().getQuery().contains("falha=true") ? 500 : 200;
                exchange.sendResponseHeaders(status, body.length);
                exchange.getResponseBody().write(body);
                exchange.close();
            });
            server.start();
            return server;
        } catch (Exception ex) { throw new IllegalStateException(ex); }
    }

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("catalogo.url", () -> "http://localhost:" + servidor.getAddress().getPort());
    }

    @AfterAll static void encerrar() { servidor.stop(0); }

    @Test void encaminhaContextoW3cParaOutroServico() throws Exception {
        String id = "4bf92f3577b34da6a3ce929d0e0e4736";
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + porta + "/consulta"))
                .header("traceparent", "00-" + id + "-00f067aa0ba902b7-01").GET().build();
        var response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(traceparent.get()).matches("00-" + id + "-[0-9a-f]{16}-01");
    }
    @Test void falhaDoCatalogoRetornaBadGateway() throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + porta + "/consulta?falha=true")).GET().build();
        var response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).isEqualTo(502);
    }

}
