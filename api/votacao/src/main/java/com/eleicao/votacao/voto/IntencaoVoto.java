package com.eleicao.votacao.voto;

import com.eleicao.votacao.TipoCandidato;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * Voto ainda nao confirmado. Existe so ate a confirmacao, porque pode ser trocado antes dela.
 * E o unico lugar em que eleitor e candidato aparecem juntos, e a linha e apagada ao confirmar.
 */
@Entity
@Table(name = "intencao_voto",
        uniqueConstraints = @UniqueConstraint(columnNames = {"eleitor_id", "eleicao_id", "cargo"}))
public class IntencaoVoto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "eleitor_id", nullable = false)
    private Long eleitorId;

    @Column(name = "eleicao_id", nullable = false)
    private Long eleicaoId;

    @Column(name = "candidato_id", nullable = false)
    private Long candidatoId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TipoCandidato cargo;

    protected IntencaoVoto() {
    }

    public IntencaoVoto(Long eleitorId, Long eleicaoId, Long candidatoId, TipoCandidato cargo) {
        this.eleitorId = eleitorId;
        this.eleicaoId = eleicaoId;
        this.candidatoId = candidatoId;
        this.cargo = cargo;
    }

    public Long getId() { return id; }
    public Long getEleitorId() { return eleitorId; }
    public Long getEleicaoId() { return eleicaoId; }
    public Long getCandidatoId() { return candidatoId; }
    public TipoCandidato getCargo() { return cargo; }

    public void trocarCandidato(Long candidatoId) {
        this.candidatoId = candidatoId;
    }
}
