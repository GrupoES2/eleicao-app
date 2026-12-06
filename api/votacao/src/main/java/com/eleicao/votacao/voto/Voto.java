package com.eleicao.votacao.voto;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Voto confirmado. Guarda so eleicao e candidato: nao ha eleitor, data nem id sequencial,
 * para que nada permita ligar o voto a quem o deu.
 */
@Entity
@Table(name = "voto")
public class Voto {

    @Id
    @Column(length = 36)
    private String id;

    @Column(name = "eleicao_id", nullable = false)
    private Long eleicaoId;

    @Column(name = "candidato_id", nullable = false)
    private Long candidatoId;

    protected Voto() {
    }

    public Voto(String id, Long eleicaoId, Long candidatoId) {
        this.id = id;
        this.eleicaoId = eleicaoId;
        this.candidatoId = candidatoId;
    }

    public String getId() { return id; }
    public Long getEleicaoId() { return eleicaoId; }
    public Long getCandidatoId() { return candidatoId; }
}
