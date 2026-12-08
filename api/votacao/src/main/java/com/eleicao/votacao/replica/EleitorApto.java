package com.eleicao.votacao.replica;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/** Eleitor autorizado a votar. So o id interessa a urna; dados pessoais ficam no cadastro. */
@Entity
@Table(name = "eleitor_apto")
public class EleitorApto {

    @Id
    private Long id;

    @Column(nullable = false)
    private boolean removido;

    @Column(name = "atualizado_em", nullable = false)
    private Instant atualizadoEm;

    protected EleitorApto() {
    }

    public EleitorApto(Long id, boolean removido, Instant atualizadoEm) {
        this.id = id;
        this.removido = removido;
        this.atualizadoEm = atualizadoEm;
    }

    public Long getId() { return id; }
    public boolean isRemovido() { return removido; }
    public Instant getAtualizadoEm() { return atualizadoEm; }

    public void atualizar(boolean removido, Instant atualizadoEm) {
        this.removido = removido;
        this.atualizadoEm = atualizadoEm;
    }
}
