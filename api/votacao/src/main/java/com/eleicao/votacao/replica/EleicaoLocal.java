package com.eleicao.votacao.replica;

import com.eleicao.votacao.StatusEleicao;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/** Copia da eleicao, com o mesmo id do cadastro. Decide sozinha se a votacao esta aberta. */
@Entity
@Table(name = "eleicao_local")
public class EleicaoLocal {

    @Id
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StatusEleicao status;

    @Column(name = "atualizado_em", nullable = false)
    private Instant atualizadoEm;

    protected EleicaoLocal() {
    }

    public EleicaoLocal(Long id, StatusEleicao status, Instant atualizadoEm) {
        this.id = id;
        this.status = status;
        this.atualizadoEm = atualizadoEm;
    }

    public Long getId() { return id; }
    public StatusEleicao getStatus() { return status; }
    public Instant getAtualizadoEm() { return atualizadoEm; }

    public void atualizar(StatusEleicao status, Instant atualizadoEm) {
        this.status = status;
        this.atualizadoEm = atualizadoEm;
    }

    public boolean estaAberta() {
        return status == StatusEleicao.ABERTA;
    }
}
