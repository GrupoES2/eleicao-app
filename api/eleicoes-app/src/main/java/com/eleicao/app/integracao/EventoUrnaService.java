package com.eleicao.app.integracao;

import com.eleicao.app.candidato.Candidato;
import com.eleicao.app.candidato.TipoCandidato;
import com.eleicao.app.eleicao.Eleicao;
import com.eleicao.app.eleicao.StatusEleicao;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/**
 * Enfileira fatos do cadastro para a urna. Todos os metodos exigem transacao em andamento
 * (MANDATORY): o evento e gravado junto com a alteracao que o originou, ou nao e gravado.
 */
@Service
public class EventoUrnaService {

    private final EventoUrnaRepository eventos;
    private final RelogioMonotonico relogio;
    private final ObjectMapper mapper;
    private final ApplicationEventPublisher publicador;

    public EventoUrnaService(EventoUrnaRepository eventos, RelogioMonotonico relogio, ObjectMapper mapper,
                             ApplicationEventPublisher publicador) {
        this.eventos = eventos;
        this.relogio = relogio;
        this.mapper = mapper;
        this.publicador = publicador;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void eleicaoAtualizada(Eleicao eleicao) {
        Instant agora = relogio.agora();
        gravar(TipoEvento.ELEICAO_ATUALIZADA, eleicao.getId(), new EleicaoPayload(eleicao.getStatus(), agora), agora);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void candidatoAtualizado(Candidato c) {
        Instant agora = relogio.agora();
        // leva o status da eleicao naquele instante; a urna recusa voto enquanto a copia nao estiver ABERTA
        CandidatoPayload payload = new CandidatoPayload(c.getNome(), c.getNumero(), c.getPartido(), c.getCargo(),
                c.getEleicao().getId(), c.getEleicao().getStatus(), agora);
        gravar(TipoEvento.CANDIDATO_ATUALIZADO, c.getId(), payload, agora);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void candidatoRemovido(Long candidatoId) {
        Instant agora = relogio.agora();
        gravar(TipoEvento.CANDIDATO_REMOVIDO, candidatoId, new Vazio(), agora);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void eleitorAtualizado(Long eleitorId) {
        Instant agora = relogio.agora();
        gravar(TipoEvento.ELEITOR_ATUALIZADO, eleitorId, new EleitorPayload(agora), agora);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void eleitorRemovido(Long eleitorId) {
        Instant agora = relogio.agora();
        gravar(TipoEvento.ELEITOR_REMOVIDO, eleitorId, new Vazio(), agora);
    }

    private void gravar(TipoEvento tipo, Long entidadeId, Object payload, Instant ocorridoEm) {
        try {
            eventos.save(new EventoUrna(tipo, entidadeId, mapper.writeValueAsString(payload), ocorridoEm));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Falha ao serializar evento " + tipo, e);
        }
        publicador.publishEvent(new EventoEnfileirado());
    }

    /** Sinaliza que ha evento novo; o publicador tenta entrega-lo logo apos o commit. */
    public record EventoEnfileirado() {
    }

    record EleicaoPayload(StatusEleicao status, Instant ocorridoEm) {
    }

    record EleitorPayload(Instant ocorridoEm) {
    }

    record CandidatoPayload(String nome, int numero, String partido, TipoCandidato cargo, Long eleicaoId,
                            StatusEleicao eleicaoStatus, Instant ocorridoEm) {
    }

    record Vazio() {
    }
}
