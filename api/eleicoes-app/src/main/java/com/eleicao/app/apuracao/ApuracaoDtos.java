package com.eleicao.app.apuracao;

import com.eleicao.app.candidato.TipoCandidato;
import com.eleicao.app.eleicao.StatusEleicao;

import java.util.List;

public final class ApuracaoDtos {

    private ApuracaoDtos() {
    }

    public record CandidatoApurado(Long candidatoId, String nome, int numero, String partido, long votos) {
    }

    public record CargoApurado(TipoCandidato cargo, long totalVotos, List<CandidatoApurado> candidatos) {
    }

    /** Acompanhamento. {@code parcial} e true enquanto a votacao nao terminou. */
    public record ApuracaoResposta(Long eleicaoId, StatusEleicao status, boolean parcial, List<CargoApurado> cargos) {
    }

    /** {@code vencedor} e nulo se ninguem votou ou se houve {@code empate} no primeiro lugar. */
    public record CargoResultado(TipoCandidato cargo, long totalVotos, List<CandidatoApurado> candidatos,
                                 CandidatoApurado vencedor, boolean empate) {
    }

    public record ResultadoResposta(Long eleicaoId, StatusEleicao status, List<CargoResultado> cargos) {
    }
}
