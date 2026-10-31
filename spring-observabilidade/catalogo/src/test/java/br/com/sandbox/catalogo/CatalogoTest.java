package br.com.sandbox.catalogo;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "management.tracing.export.otlp.enabled=false")
class CatalogoTest {
    @LocalServerPort int porta;

    int consultar(String query) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + porta + "/catalogo" + query)).GET().build();
        return HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString()).statusCode();
    }

    @Test void consultaNormalEComFalhaControlada() throws Exception {
        assertThat(consultar("")).isEqualTo(200);
        assertThat(consultar("?falha=true")).isEqualTo(500);
        assertThat(consultar("?atrasoMs=-1")).isEqualTo(400);
    }
}
