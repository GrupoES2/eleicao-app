package com.eleicao.votacao.voto;

import com.eleicao.votacao.TipoCandidato;
import com.eleicao.votacao.erro.NegocioException;
import com.eleicao.votacao.replica.CandidatoLocal;
import com.eleicao.votacao.replica.CandidatoLocalRepository;
import com.eleicao.votacao.replica.EleicaoLocal;
import com.eleicao.votacao.replica.EleicaoLocalRepository;
import com.eleicao.votacao.replica.EleitorAptoRepository;
import com.eleicao.votacao.voto.VotoDtos.CandidatoCedula;
import com.eleicao.votacao.voto.VotoDtos.ComprovanteResposta;
import com.eleicao.votacao.voto.VotoDtos.IntencaoResposta;
import com.eleicao.votacao.voto.VotoDtos.ParticipacaoResposta;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Regras da votacao. Decide tudo com a copia local: nao chama nenhum outro servico.
 * Fluxo: registrar (intencao) e depois confirmar (voto + participacao, intencao apagada).
 */
@Service
public class VotoService {

    private final EleicaoLocalRepository eleicoes;
    private final EleitorAptoRepository eleitores;
    private final CandidatoLocalRepository candidatos;
    private final IntencaoVotoRepository intencoes;
    private final VotoRepository votos;
    private final ParticipacaoRepository participacoes;

    public VotoService(EleicaoLocalRepository eleicoes, EleitorAptoRepository eleitores,
                       CandidatoLocalRepository candidatos, IntencaoVotoRepository intencoes,
                       VotoRepository votos, ParticipacaoRepository participacoes) {
        this.eleicoes = eleicoes;
        this.eleitores = eleitores;
        this.candidatos = candidatos;
        this.intencoes = intencoes;
        this.votos = votos;
        this.participacoes = participacoes;
    }

    @Transactional(readOnly = true)
    public List<CandidatoCedula> cedula(long eleitorId, long eleicaoId, TipoCandidato cargo) {
        exigirVotacaoAberta(eleitorId, eleicaoId);
        return candidatos.findByEleicaoIdAndRemovidoFalseOrderByCargoAscNumeroAsc(eleicaoId).stream()
                .filter(c -> cargo == null || c.getCargo() == cargo)
                .map(VotoService::paraCedula)
                .toList();
    }

    @Transactional
    public IntencaoResposta registrar(long eleitorId, long eleicaoId, long candidatoId) {
        exigirVotacaoAberta(eleitorId, eleicaoId);
        CandidatoLocal candidato = candidatoDaEleicao(eleicaoId, candidatoId);
        exigirQueNaoVotou(eleitorId, eleicaoId, candidato.getCargo());

        // antes de confirmar o eleitor pode trocar de candidato
        IntencaoVoto intencao = intencoes
                .findByEleitorIdAndEleicaoIdAndCargo(eleitorId, eleicaoId, candidato.getCargo())
                .orElse(null);
        if (intencao == null) {
            intencoes.save(new IntencaoVoto(eleitorId, eleicaoId, candidatoId, candidato.getCargo()));
        } else {
            intencao.trocarCandidato(candidatoId);
        }
        return new IntencaoResposta(eleicaoId, candidato.getCargo(), paraCedula(candidato), false);
    }

    @Transactional
    public ComprovanteResposta confirmar(long eleitorId, long eleicaoId, long candidatoId) {
        exigirVotacaoAberta(eleitorId, eleicaoId);
        CandidatoLocal candidato = candidatoDaEleicao(eleicaoId, candidatoId);
        TipoCandidato cargo = candidato.getCargo();
        exigirQueNaoVotou(eleitorId, eleicaoId, cargo);

        IntencaoVoto intencao = intencoes.findByEleitorIdAndEleicaoIdAndCargo(eleitorId, eleicaoId, cargo)
                .filter(i -> i.getCandidatoId().equals(candidatoId))
                .orElseThrow(() -> NegocioException.naoProcessavel(
                        "Nenhum voto registrado para este candidato. Registre o voto antes de confirmar"));

        // a restricao unica de participacao barra a corrida de duas confirmacoes simultaneas
        participacoes.saveAndFlush(new Participacao(UUID.randomUUID().toString(), eleitorId, eleicaoId, cargo));
        votos.save(new Voto(UUID.randomUUID().toString(), eleicaoId, candidatoId));
        intencoes.delete(intencao);
        return new ComprovanteResposta(eleicaoId, cargo, true);
    }

    @Transactional(readOnly = true)
    public ParticipacaoResposta participacao(long eleitorId, long eleicaoId) {
        List<TipoCandidato> cargos = participacoes.findByEleitorIdAndEleicaoId(eleitorId, eleicaoId).stream()
                .map(Participacao::getCargo)
                .sorted(Comparator.naturalOrder())
                .toList();
        return new ParticipacaoResposta(eleicaoId, cargos);
    }

    private void exigirVotacaoAberta(long eleitorId, long eleicaoId) {
        boolean apto = eleitores.findById(eleitorId).filter(e -> !e.isRemovido()).isPresent();
        if (!apto) {
            throw NegocioException.proibido("Usuario nao e um eleitor apto a votar");
        }
        EleicaoLocal eleicao = eleicoes.findById(eleicaoId)
                .orElseThrow(() -> NegocioException.naoEncontrado("Eleicao nao encontrada"));
        if (!eleicao.estaAberta()) {
            throw NegocioException.conflito("A eleicao nao esta aberta para votacao");
        }
    }

    private CandidatoLocal candidatoDaEleicao(long eleicaoId, long candidatoId) {
        return candidatos.findById(candidatoId)
                .filter(c -> !c.isRemovido() && c.getEleicaoId().equals(eleicaoId))
                .orElseThrow(() -> NegocioException.naoEncontrado("Candidato nao encontrado nesta eleicao"));
    }

    private void exigirQueNaoVotou(long eleitorId, long eleicaoId, TipoCandidato cargo) {
        if (participacoes.existsByEleitorIdAndEleicaoIdAndCargo(eleitorId, eleicaoId, cargo)) {
            throw NegocioException.conflito("Eleitor ja votou para o cargo " + cargo);
        }
    }

    private static CandidatoCedula paraCedula(CandidatoLocal c) {
        return new CandidatoCedula(c.getId(), c.getNome(), c.getNumero(), c.getPartido(), c.getCargo());
    }
}
