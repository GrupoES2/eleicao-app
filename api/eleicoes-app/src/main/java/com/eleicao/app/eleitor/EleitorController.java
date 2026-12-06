package com.eleicao.app.eleitor;

import com.eleicao.app.eleitor.EleitorDtos.EleitorRequest;
import com.eleicao.app.eleitor.EleitorDtos.EleitorResponse;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Eleitores", description = "Gerenciamento de eleitores. Somente o perfil CHEFE.")
@RestController
@RequestMapping("/eleitores")
public class EleitorController {

    private final EleitorService servico;

    public EleitorController(EleitorService servico) {
        this.servico = servico;
    }

    @Operation(summary = "Cadastrar eleitor")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EleitorResponse cadastrar(@Valid @RequestBody EleitorRequest pedido) {
        return servico.cadastrar(pedido);
    }

    @Operation(summary = "Listar eleitores")
    @GetMapping
    public List<EleitorResponse> listar() {
        return servico.listar();
    }

    @Operation(summary = "Consultar eleitor")
    @GetMapping("/{id}")
    public EleitorResponse buscar(@PathVariable Long id) {
        return servico.buscar(id);
    }

    @Operation(summary = "Alterar eleitor", description = "Senha vazia mantem a senha atual.")
    @PutMapping("/{id}")
    public EleitorResponse alterar(@PathVariable Long id, @Valid @RequestBody EleitorRequest pedido) {
        return servico.alterar(id, pedido);
    }

    @Operation(summary = "Excluir eleitor")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluir(@PathVariable Long id) {
        servico.excluir(id);
    }
}
