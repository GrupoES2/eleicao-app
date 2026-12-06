package com.eleicao.votacao.replica;

import com.eleicao.votacao.TipoCandidato;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/** Copia do candidato, com o mesmo id do cadastro. */
@Entity
@Table(name = "candidato_local")
public class CandidatoLocal {

    @Id
    private Long id;

    @Column(nullable = false)
    private String nome;

    @Column(nullable = false)
    private int numero;

    @Column(nullable = false)
    private String partido;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TipoCandidato cargo;

    @Column(name = "eleicao_id", nullable = false)
    private Long eleicaoId;

    @Column(nullable = false)
    private boolean removido;

    @Column(name = "atualizado_em", nullable = false)
    private Instant atualizadoEm;

    protected CandidatoLocal() {
    }

    public CandidatoLocal(Long id) {
        this.id = id;
    }

    public void preencher(String nome, int numero, String partido, TipoCandidato cargo, Long eleicaoId,
                          boolean removido, Instant atualizadoEm) {
        this.nome = nome;
        this.numero = numero;
        this.partido = partido;
        this.cargo = cargo;
        this.eleicaoId = eleicaoId;
        this.removido = removido;
        this.atualizadoEm = atualizadoEm;
    }

    public Long getId() { return id; }
    public String getNome() { return nome; }
    public int getNumero() { return numero; }
    public String getPartido() { return partido; }
    public TipoCandidato getCargo() { return cargo; }
    public Long getEleicaoId() { return eleicaoId; }
    public boolean isRemovido() { return removido; }
    public Instant getAtualizadoEm() { return atualizadoEm; }

    public void marcarRemovido(Instant atualizadoEm) {
        this.removido = true;
        this.atualizadoEm = atualizadoEm;
    }
}
