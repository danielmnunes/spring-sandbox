package br.com.sandbox.catalogo;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
class CatalogoController {
    private static final Logger log = LoggerFactory.getLogger(CatalogoController.class);

    @GetMapping("/catalogo")
    String consultar(@RequestParam(defaultValue = "false") boolean falha,
                     @RequestParam(defaultValue = "0") int atrasoMs) throws InterruptedException {
        if (atrasoMs < 0 || atrasoMs > 5000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "atrasoMs deve estar entre 0 e 5000");
        }
        if (atrasoMs > 0) Thread.sleep(atrasoMs);
        if (falha) {
            log.warn("Falha simulada no catálogo");
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Falha simulada");
        }
        log.info("Catálogo consultado");
        return "Produto fictício disponível";
    }
}
