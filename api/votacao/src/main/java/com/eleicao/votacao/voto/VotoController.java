package com.eleicao.votacao.voto;

import com.eleicao.votacao.TipoCandidato;
import com.eleicao.votacao.auth.UsuarioAutenticado;
import com.eleicao.votacao.voto.VotoDtos.CandidatoCedula;
import com.eleicao.votacao.voto.VotoDtos.ComprovanteResposta;
import com.eleicao.votacao.voto.VotoDtos.IntencaoResposta;
import com.eleicao.votacao.voto.VotoDtos.ParticipacaoResposta;
import com.eleicao.votacao.voto.VotoDtos.VotoRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Votacao", description = "Cedula e votos. Exige token com perfil ELEITOR.")
@RestController
@RequestMapping("/eleicoes/{eleicaoId}")
public class VotoController {

    private final VotoService servico;

    public VotoController(VotoService servico) {
        this.servico = servico;
    }

    @Operation(summary = "Candidatos disponiveis na cedula",
            description = "So responde com a eleicao ABERTA. O parametro cargo filtra por cargo.")
    @GetMapping("/candidatos")
    public List<CandidatoCedula> cedula(@AuthenticationPrincipal UsuarioAutenticado usuario,
                                        @PathVariable Long eleicaoId,
                                        @RequestParam(required = false) TipoCandidato cargo) {
        return servico.cedula(usuario.id(), eleicaoId, cargo);
    }

    @Operation(summary = "Registrar o voto (ainda nao definitivo)",
            description = "Grava a intencao. Registrar de novo para o mesmo cargo troca o candidato.")
    @PostMapping("/votos")
    @ResponseStatus(HttpStatus.CREATED)
    public IntencaoResposta registrar(@AuthenticationPrincipal UsuarioAutenticado usuario,
                                      @PathVariable Long eleicaoId,
                                      @Valid @RequestBody VotoRequest corpo) {
        return servico.registrar(usuario.id(), eleicaoId, corpo.candidatoId());
    }

    @Operation(summary = "Confirmar o voto",
            description = "Torna o voto definitivo. O candidato informado deve ser o do registro.")
    @PostMapping("/votos/confirmacao")
    @ResponseStatus(HttpStatus.CREATED)
    public ComprovanteResposta confirmar(@AuthenticationPrincipal UsuarioAutenticado usuario,
                                         @PathVariable Long eleicaoId,
                                         @Valid @RequestBody VotoRequest corpo) {
        return servico.confirmar(usuario.id(), eleicaoId, corpo.candidatoId());
    }

    @Operation(summary = "Cargos em que o eleitor autenticado ja votou",
            description = "Nao informa em quem o eleitor votou.")
    @GetMapping("/participacao")
    public ParticipacaoResposta participacao(@AuthenticationPrincipal UsuarioAutenticado usuario,
                                             @PathVariable Long eleicaoId) {
        return servico.participacao(usuario.id(), eleicaoId);
    }
}
