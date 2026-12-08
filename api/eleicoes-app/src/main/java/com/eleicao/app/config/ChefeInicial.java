package com.eleicao.app.config;

import com.eleicao.app.usuario.Perfil;
import com.eleicao.app.usuario.Usuario;
import com.eleicao.app.usuario.UsuarioRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** Cria o chefe da secao na primeira inicializacao. Troque a senha padrao fora do desenvolvimento. */
@Component
public class ChefeInicial implements ApplicationRunner {

    private final UsuarioRepository usuarios;
    private final PasswordEncoder encoder;
    private final String login;
    private final String senha;
    private final String nome;

    public ChefeInicial(UsuarioRepository usuarios, PasswordEncoder encoder,
                        @Value("${chefe.login}") String login,
                        @Value("${chefe.senha}") String senha,
                        @Value("${chefe.nome}") String nome) {
        this.usuarios = usuarios;
        this.encoder = encoder;
        this.login = login;
        this.senha = senha;
        this.nome = nome;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!usuarios.existsByLogin(login)) {
            usuarios.save(new Usuario(nome, login, encoder.encode(senha), Perfil.CHEFE));
        }
    }
}
