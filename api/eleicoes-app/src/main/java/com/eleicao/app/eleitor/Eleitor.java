package com.eleicao.app.eleitor;

import com.eleicao.app.usuario.Perfil;
import com.eleicao.app.usuario.Usuario;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** Eleitor: usuario com titulo de eleitor. Precisa estar cadastrado para votar. */
@Entity
@Table(name = "eleitor")
public class Eleitor extends Usuario {

    @Column(name = "titulo_eleitor", nullable = false, unique = true)
    private String tituloEleitor;

    protected Eleitor() {
    }

    public Eleitor(String nome, String login, String senhaHash, String tituloEleitor) {
        super(nome, login, senhaHash, Perfil.ELEITOR);
        this.tituloEleitor = tituloEleitor;
    }

    public String getTituloEleitor() { return tituloEleitor; }

    public void setTituloEleitor(String tituloEleitor) { this.tituloEleitor = tituloEleitor; }
}
