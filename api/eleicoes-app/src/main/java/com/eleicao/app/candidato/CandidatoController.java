package com.eleicao.app.candidato;

import com.eleicao.app.candidato.CandidatoDtos.CandidatoRequest;
import com.eleicao.app.candidato.CandidatoDtos.CandidatoResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Candidatos", description = "Gerenciamento de candidatos. Somente o perfil CHEFE.")
@RestController
@RequestMapping("/candidatos")
public class CandidatoController {

    private final CandidatoService servico;

    public CandidatoController(CandidatoService servico) {
        this.servico = servico;
    }

    @Operation(summary = "Cadastrar candidato",
            description = "Associa o candidato a um cargo e a uma eleicao AGENDADA. O numero e unico por cargo e eleicao.")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CandidatoResponse cadastrar(@Valid @RequestBody CandidatoRequest pedido) {
        return servico.cadastrar(pedido);
    }

    @Operation(summary = "Listar candidatos", description = "Filtros opcionais: eleicaoId e cargo.")
    @GetMapping
    public List<CandidatoResponse> listar(@RequestParam(required = false) Long eleicaoId,
                                          @RequestParam(required = false) TipoCandidato cargo) {
        return servico.listar(eleicaoId, cargo);
    }

    @Operation(summary = "Consultar candidato")
    @GetMapping("/{id}")
    public CandidatoResponse buscar(@PathVariable Long id) {
        return servico.buscar(id);
    }

    @Operation(summary = "Alterar candidato",
            description = "Senha vazia mantem a atual. Apos a abertura da eleicao, so nome, partido e credenciais mudam.")
    @PutMapping("/{id}")
    public CandidatoResponse alterar(@PathVariable Long id, @Valid @RequestBody CandidatoRequest pedido) {
        return servico.alterar(id, pedido);
    }

    @Operation(summary = "Excluir candidato",
            description = "Consulta a urna. Recusa (409) se ja houver voto e (503) se a urna nao responder.")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluir(@PathVariable Long id) {
        servico.excluir(id);
    }
}
