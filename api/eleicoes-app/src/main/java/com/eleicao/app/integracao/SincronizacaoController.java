package com.eleicao.app.integracao;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@Tag(name = "Eleicoes")
@RestController
@RequestMapping("/eleicoes")
public class SincronizacaoController {

    private final SincronizacaoService servico;

    public SincronizacaoController(SincronizacaoService servico) {
        this.servico = servico;
    }

    @Operation(summary = "Reenviar o cadastro a urna",
            description = "Use depois de reiniciar a urna, cujo banco e em memoria. Somente o CHEFE.")
    @PostMapping("/{id}/sincronizacao")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public Map<String, Integer> sincronizar(@PathVariable Long id) {
        return Map.of("eventosEnfileirados", servico.sincronizar(id));
    }
}
