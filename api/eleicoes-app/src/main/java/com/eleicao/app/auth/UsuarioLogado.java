package com.eleicao.app.auth;

import com.eleicao.app.usuario.Perfil;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

/**
 * Principal da requisicao, tanto no login por token (sem senha) quanto no HTTP Basic (com hash,
 * para o Spring conferir). Os controllers leem o id e o perfil daqui.
 */
public record UsuarioLogado(Long id, String login, String senhaHash, Perfil perfil) implements UserDetails {

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + perfil.name()));
    }

    @Override
    public String getPassword() {
        return senhaHash;
    }

    @Override
    public String getUsername() {
        return login;
    }
}
