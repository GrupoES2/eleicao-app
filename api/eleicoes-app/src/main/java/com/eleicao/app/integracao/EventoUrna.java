package com.eleicao.app.integracao;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * Fato do cadastro a ser entregue a urna. Gravado na mesma transacao da alteracao (padrao outbox):
 * se o cadastro foi salvo, o evento existe, mesmo com a urna fora do ar.
 */
@Entity
@Table(name = "evento_urna", indexes = @Index(name = "idx_evento_urna_publicado", columnList = "publicado, id"))
public class EventoUrna {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TipoEvento tipo;

    @Column(name = "entidade_id", nullable = false)
    private Long entidadeId;

    @Column(nullable = false, length = 2000)
    private String payload;

    @Column(name = "ocorrido_em", nullable = false)
    private Instant ocorridoEm;

    @Column(nullable = false)
    private boolean publicado;

    protected EventoUrna() {
    }

    public EventoUrna(TipoEvento tipo, Long entidadeId, String payload, Instant ocorridoEm) {
        this.tipo = tipo;
        this.entidadeId = entidadeId;
        this.payload = payload;
        this.ocorridoEm = ocorridoEm;
    }

    public Long getId() { return id; }
    public TipoEvento getTipo() { return tipo; }
    public Long getEntidadeId() { return entidadeId; }
    public String getPayload() { return payload; }
    public Instant getOcorridoEm() { return ocorridoEm; }
    public boolean isPublicado() { return publicado; }

    public void marcarPublicado() {
        this.publicado = true;
    }
}
