package com.eleicao.votacao.voto;

import com.eleicao.votacao.TipoCandidato;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * Registra que o eleitor ja votou para o cargo, sem dizer em quem. A restricao unica e o que
 * impede voto duplo, mesmo com confirmacoes simultaneas.
 */
@Entity
@Table(name = "participacao",
        uniqueConstraints = @UniqueConstraint(columnNames = {"eleitor_id", "eleicao_id", "cargo"}))
public class Participacao {

    @Id
    @Column(length = 36)
    private String id;

    @Column(name = "eleitor_id", nullable = false)
    private Long eleitorId;

    @Column(name = "eleicao_id", nullable = false)
    private Long eleicaoId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TipoCandidato cargo;

    protected Participacao() {
    }

    public Participacao(String id, Long eleitorId, Long eleicaoId, TipoCandidato cargo) {
        this.id = id;
        this.eleitorId = eleitorId;
        this.eleicaoId = eleicaoId;
        this.cargo = cargo;
    }

    public String getId() { return id; }
    public Long getEleitorId() { return eleitorId; }
    public Long getEleicaoId() { return eleicaoId; }
    public TipoCandidato getCargo() { return cargo; }
}
