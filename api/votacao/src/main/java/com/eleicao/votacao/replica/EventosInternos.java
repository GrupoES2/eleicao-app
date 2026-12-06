package com.eleicao.votacao.replica;

import com.eleicao.votacao.StatusEleicao;
import com.eleicao.votacao.TipoCandidato;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;

/** Contratos JSON da API interna entre o cadastro e a urna. */
public final class EventosInternos {

    private EventosInternos() {
    }

    public record EleicaoEvento(@NotNull StatusEleicao status, @NotNull Instant ocorridoEm) {
    }

    public record EleitorEvento(@NotNull Instant ocorridoEm) {
    }

    public record CandidatoEvento(
            @NotBlank String nome,
            @NotNull Integer numero,
            @NotBlank String partido,
            @NotNull TipoCandidato cargo,
            @NotNull Long eleicaoId,
            @NotNull StatusEleicao eleicaoStatus,
            @NotNull Instant ocorridoEm) {
    }

    public record Aplicacao(boolean aplicado) {
    }

    public record PossuiVotos(boolean possuiVotos) {
    }

    public record ContagemCandidato(Long candidatoId, long votos) {
    }

    public record Contagem(Long eleicaoId, String status, java.util.List<ContagemCandidato> votos) {
    }
}
