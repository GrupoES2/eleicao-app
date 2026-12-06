package com.eleicao.app.voto;

import jakarta.persistence.*;

@Entity
@Table(name = "voto")
public class Voto {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long eleicaoId;
    private Long candidatoId;
    private Long eleitorId;
    private String cargo;

    public Long getEleicaoId() { return eleicaoId; }
    public void setEleicaoId(Long eleicaoId) { this.eleicaoId = eleicaoId; }
    public Long getCandidatoId() { return candidatoId; }
    public void setCandidatoId(Long candidatoId) { this.candidatoId = candidatoId; }
    public Long getEleitorId() { return eleitorId; }
    public void setEleitorId(Long eleitorId) { this.eleitorId = eleitorId; }
    public String getCargo() { return cargo; }
    public void setCargo(String cargo) { this.cargo = cargo; }
}