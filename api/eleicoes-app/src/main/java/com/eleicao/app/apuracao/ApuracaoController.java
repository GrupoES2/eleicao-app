package com.eleicao.app.apuracao;

import com.eleicao.app.apuracao.ApuracaoDtos.ApuracaoResposta;
import com.eleicao.app.apuracao.ApuracaoDtos.ResultadoResposta;
import com.eleicao.app.auth.UsuarioLogado;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Apuracao", description = "Acompanhamento e resultado. Candidato ve apenas o cargo em que concorre.")
@RestController
@RequestMapping("/eleicoes/{eleicaoId}")
public class ApuracaoController {

    private final ApuracaoService servico;

    public ApuracaoController(ApuracaoService servico) {
        this.servico = servico;
    }

    @Operation(summary = "Acompanhar a votacao",
            description = "Votos por candidato, em tempo real, com a eleicao ABERTA ou ENCERRADA. "
                    + "Eleitor e chefe veem todos os cargos; candidato, so o seu.")
    @GetMapping("/apuracao")
    public ApuracaoResposta acompanhar(@PathVariable Long eleicaoId, @AuthenticationPrincipal UsuarioLogado usuario) {
        return servico.acompanhar(eleicaoId, usuario);
    }

    @Operation(summary = "Resultado final",
            description = "So apos o encerramento. Traz votos por candidato e o mais votado de cada cargo.")
    @GetMapping("/resultado")
    public ResultadoResposta resultado(@PathVariable Long eleicaoId, @AuthenticationPrincipal UsuarioLogado usuario) {
        return servico.resultado(eleicaoId, usuario);
    }
}
