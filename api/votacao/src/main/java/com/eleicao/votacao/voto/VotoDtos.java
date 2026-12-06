package com.eleicao.votacao.voto;

import com.eleicao.votacao.TipoCandidato;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public final class VotoDtos {

    private VotoDtos() {
    }

    public record VotoRequest(
            @io.swagger.v3.oas.annotations.media.Schema(example = "1", description = "Id do candidato na cedula")
            @NotNull(message = "candidatoId e obrigatorio") Long candidatoId) {
    }

    public record CandidatoCedula(Long id, String nome, int numero, String partido, TipoCandidato cargo) {
    }

    /** Resposta do registro: o que o eleitor vai confirmar. */
    public record IntencaoResposta(Long eleicaoId, TipoCandidato cargo, CandidatoCedula candidato, boolean confirmado) {
    }

    /** Resposta da confirmacao: so diz que o cargo foi votado, nunca em quem. */
    public record ComprovanteResposta(Long eleicaoId, TipoCandidato cargo, boolean confirmado) {
    }

    public record ParticipacaoResposta(Long eleicaoId, List<TipoCandidato> cargosVotados) {
    }
}
