package com.eleicao.app.integracao;

import com.eleicao.app.candidato.Candidato;
import com.eleicao.app.candidato.CandidatoRepository;
import com.eleicao.app.eleicao.Eleicao;
import com.eleicao.app.eleicao.EleicaoRepository;
import com.eleicao.app.eleitor.Eleitor;
import com.eleicao.app.eleitor.EleitorRepository;
import com.eleicao.app.erro.NegocioException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reenfileira o estado atual de uma eleicao, seus candidatos e todos os eleitores. Serve para refazer a
 * copia da urna depois que ela foi reiniciada (o banco dela e em memoria) sem editar cada cadastro.
 */
@Service
public class SincronizacaoService {

    private final EleicaoRepository eleicoes;
    private final CandidatoRepository candidatos;
    private final EleitorRepository eleitores;
    private final EventoUrnaService eventos;

    public SincronizacaoService(EleicaoRepository eleicoes, CandidatoRepository candidatos,
                                EleitorRepository eleitores, EventoUrnaService eventos) {
        this.eleicoes = eleicoes;
        this.candidatos = candidatos;
        this.eleitores = eleitores;
        this.eventos = eventos;
    }

    /** Devolve quantos eventos foram enfileirados. */
    @Transactional
    public int sincronizar(Long eleicaoId) {
        Eleicao eleicao = eleicoes.findById(eleicaoId)
                .orElseThrow(() -> NegocioException.naoEncontrado("Eleicao nao encontrada"));
        int total = 0;
        eventos.eleicaoAtualizada(eleicao);
        total++;
        for (Candidato c : candidatos.listarDaEleicao(eleicaoId)) {
            eventos.candidatoAtualizado(c);
            total++;
        }
        for (Eleitor e : eleitores.findAll()) {
            eventos.eleitorAtualizado(e.getId());
            total++;
        }
        return total;
    }
}
