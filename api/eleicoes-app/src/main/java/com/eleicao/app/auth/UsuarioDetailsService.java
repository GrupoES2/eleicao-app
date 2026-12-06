package com.eleicao.app.auth;

import com.eleicao.app.usuario.UsuarioRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/** Carrega o usuario pelo login para o HTTP Basic dos endpoints do chefe. */
@Service
public class UsuarioDetailsService implements UserDetailsService {

    private final UsuarioRepository usuarios;

    public UsuarioDetailsService(UsuarioRepository usuarios) {
        this.usuarios = usuarios;
    }

    @Override
    public UserDetails loadUserByUsername(String login) throws UsernameNotFoundException {
        return usuarios.findByLogin(login)
                .map(u -> new UsuarioLogado(u.getId(), u.getLogin(), u.getSenhaHash(), u.getPerfil()))
                .orElseThrow(() -> new UsernameNotFoundException("Usuario nao encontrado"));
    }
}
