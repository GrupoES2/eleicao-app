package com.eleicao.votacao.replica;

import com.eleicao.votacao.StatusEleicao;
import com.eleicao.votacao.erro.NegocioException;
import com.eleicao.votacao.replica.EventosInternos.CandidatoEvento;
import com.eleicao.votacao.replica.EventosInternos.Contagem;
import com.eleicao.votacao.replica.EventosInternos.ContagemCandidato;
import com.eleicao.votacao.voto.VotoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/**
 * Mantem a copia local do cadastro. Um evento so vale se {@code ocorridoEm} for posterior ao
 * {@code atualizadoEm} da copia; evento atrasado e ignorado e nao desfaz uma abertura mais nova.
 */
@Service
public class ReplicaService {

    private final EleicaoLocalRepository eleicoes;
    private final EleitorAptoRepository eleitores;
    private final CandidatoLocalRepository candidatos;
    private final VotoRepository votos;

    public ReplicaService(EleicaoLocalRepository eleicoes, EleitorAptoRepository eleitores,
                          CandidatoLocalRepository candidatos, VotoRepository votos) {
        this.eleicoes = eleicoes;
        this.eleitores = eleitores;
        this.candidatos = candidatos;
        this.votos = votos;
    }

    @Transactional
    public boolean aplicarEleicao(Long id, StatusEleicao status, Instant ocorridoEm) {
        return atualizarEleicao(id, status, ocorridoEm);
    }

    @Transactional
    public boolean aplicarEleitor(Long id, boolean removido, Instant ocorridoEm) {
        EleitorApto eleitor = eleitores.findById(id).orElse(null);
        if (eleitor == null) {
            eleitores.save(new EleitorApto(id, removido, ocorridoEm));
            return true;
        }
        if (!ocorridoEm.isAfter(eleitor.getAtualizadoEm())) {
            return false;
        }
        eleitor.atualizar(removido, ocorridoEm);
        return true;
    }

    @Transactional
    public boolean aplicarCandidato(Long id, CandidatoEvento e) {
        // a eleicao vem junto com o candidato, no status que tinha naquele instante
        boolean aplicou = atualizarEleicao(e.eleicaoId(), e.eleicaoStatus(), e.ocorridoEm());

        CandidatoLocal candidato = candidatos.findById(id).orElse(null);
        if (candidato == null) {
            candidato = new CandidatoLocal(id);
        } else if (!e.ocorridoEm().isAfter(candidato.getAtualizadoEm())) {
            return aplicou;
        }
        candidato.preencher(e.nome(), e.numero(), e.partido(), e.cargo(), e.eleicaoId(), false, e.ocorridoEm());
        candidatos.save(candidato);
        return true;
    }

    /** Remove o candidato da copia. Recusa com 409 se ele ja recebeu voto confirmado. */
    @Transactional
    public boolean removerCandidato(Long id, Instant ocorridoEm) {
        if (votos.existsByCandidatoId(id)) {
            throw NegocioException.conflito("Candidato ja recebeu votos e nao pode ser removido");
        }
        CandidatoLocal candidato = candidatos.findById(id).orElse(null);
        if (candidato == null || !ocorridoEm.isAfter(candidato.getAtualizadoEm())) {
            return false;
        }
        candidato.marcarRemovido(ocorridoEm);
        return true;
    }

    @Transactional(readOnly = true)
    public boolean candidatoPossuiVotos(Long id) {
        return votos.existsByCandidatoId(id);
    }

    @Transactional(readOnly = true)
    public Contagem contar(Long eleicaoId) {
        EleicaoLocal eleicao = eleicoes.findById(eleicaoId)
                .orElseThrow(() -> NegocioException.naoEncontrado("Eleicao desconhecida pela urna"));
        List<ContagemCandidato> contagem = votos.contarPorCandidato(eleicaoId).stream()
                .map(linha -> new ContagemCandidato((Long) linha[0], (Long) linha[1]))
                .toList();
        return new Contagem(eleicaoId, eleicao.getStatus().name(), contagem);
    }

    private boolean atualizarEleicao(Long id, StatusEleicao status, Instant ocorridoEm) {
        EleicaoLocal eleicao = eleicoes.findById(id).orElse(null);
        if (eleicao == null) {
            eleicoes.save(new EleicaoLocal(id, status, ocorridoEm));
            return true;
        }
        if (!ocorridoEm.isAfter(eleicao.getAtualizadoEm())) {
            return false;
        }
        eleicao.atualizar(status, ocorridoEm);
        return true;
    }
}
