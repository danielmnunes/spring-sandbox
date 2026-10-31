package br.com.sandbox.gateway;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

@RestController
class ConsultaController {
    private static final Logger log = LoggerFactory.getLogger(ConsultaController.class);
    private final RestClient catalogo;

    ConsultaController(RestClient.Builder builder, @Value("${catalogo.url}") String url) {
        this.catalogo = builder.baseUrl(url).build();
    }

    @GetMapping("/consulta")
    String consultar(@RequestParam(defaultValue = "false") boolean falha,
                     @RequestParam(defaultValue = "0") int atrasoMs) {
        log.info("Consultando catálogo; falha={}, atrasoMs={}", falha, atrasoMs);
        try {
            return catalogo.get().uri(uri -> uri.path("/catalogo")
                    .queryParam("falha", falha).queryParam("atrasoMs", atrasoMs).build())
                    .retrieve().body(String.class);
        } catch (RestClientResponseException ex) {
            log.warn("Catálogo respondeu com status {}", ex.getStatusCode().value());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Falha no catálogo", ex);
        }
    }
}
