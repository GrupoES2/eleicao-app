package com.eleicao.app.eleicao;

import com.eleicao.app.eleicao.EleicaoDtos.EleicaoRequest;
import com.eleicao.app.eleicao.EleicaoDtos.EleicaoResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.DeleteMapping;

import java.util.List;

@Tag(name = "Eleicoes", description = "Consulta liberada a qualquer usuario autenticado; alteracoes somente do CHEFE.")
@RestController
@RequestMapping("/eleicoes")
public class EleicaoController {

    private final EleicaoService servico;

    public EleicaoController(EleicaoService servico) {
        this.servico = servico;
    }

    @Operation(summary = "Cadastrar eleicao", description = "Nasce AGENDADA. Turno 1 ou 2.")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EleicaoResponse cadastrar(@Valid @RequestBody EleicaoRequest pedido) {
        return servico.cadastrar(pedido);
    }

    @Operation(summary = "Listar eleicoes")
    @GetMapping
    public List<EleicaoResponse> listar() {
        return servico.listar();
    }

    @Operation(summary = "Consultar a situacao de uma eleicao")
    @GetMapping("/{id}")
    public EleicaoResponse consultar(@PathVariable Long id) {
        return servico.consultar(id);
    }

    @Operation(summary = "Alterar data, turno e horarios", description = "Somente enquanto AGENDADA.")
    @PutMapping("/{id}")
    public EleicaoResponse alterar(@PathVariable Long id, @Valid @RequestBody EleicaoRequest pedido) {
        return servico.alterar(id, pedido);
    }

    @Operation(summary = "Abrir a votacao", description = "AGENDADA para ABERTA. Somente o CHEFE.")
    @PostMapping("/{id}/abertura")
    public EleicaoResponse abrir(@PathVariable Long id) {
        return servico.abrir(id);
    }

    @Operation(summary = "Encerrar a votacao", description = "ABERTA para ENCERRADA. Nenhum voto e aceito depois.")
    @PostMapping("/{id}/encerramento")
    public EleicaoResponse encerrar(@PathVariable Long id) {
        return servico.encerrar(id);
    }

    @Operation(summary = "Excluir eleição")
    @org.springframework.web.bind.annotation.DeleteMapping("/{id}")
    @org.springframework.web.bind.annotation.ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
    public void excluir(@org.springframework.web.bind.annotation.PathVariable Long id) {
        servico.excluir(id);
    }
}
