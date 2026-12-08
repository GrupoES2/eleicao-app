package com.eleicao.app.candidato;

import com.eleicao.app.eleicao.Eleicao;
import com.eleicao.app.usuario.Perfil;
import com.eleicao.app.usuario.Usuario;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/** Candidato: usuario com numero, partido, cargo e a eleicao em que concorre. */
@Entity
@Table(name = "candidato",
        uniqueConstraints = @UniqueConstraint(columnNames = {"eleicao_id", "cargo", "numero"}))
public class Candidato extends Usuario {

    @Column(nullable = false)
    private int numero;

    @Column(nullable = false)
    private String partido;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TipoCandidato cargo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "eleicao_id", nullable = false)
    private Eleicao eleicao;

    protected Candidato() {
    }

    public Candidato(String nome, String login, String senhaHash, int numero, String partido,
                     TipoCandidato cargo, Eleicao eleicao) {
        super(nome, login, senhaHash, Perfil.CANDIDATO);
        this.numero = numero;
        this.partido = partido;
        this.cargo = cargo;
        this.eleicao = eleicao;
    }

    public int getNumero() { return numero; }
    public String getPartido() { return partido; }
    public TipoCandidato getCargo() { return cargo; }
    public Eleicao getEleicao() { return eleicao; }

    public void setNumero(int numero) { this.numero = numero; }
    public void setPartido(String partido) { this.partido = partido; }
    public void setCargo(TipoCandidato cargo) { this.cargo = cargo; }
    public void setEleicao(Eleicao eleicao) { this.eleicao = eleicao; }
}
