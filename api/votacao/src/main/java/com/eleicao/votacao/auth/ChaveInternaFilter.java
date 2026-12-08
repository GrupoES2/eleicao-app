package com.eleicao.votacao.auth;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;

/** Autentica trafego de maquina em {@code /interno/**} pelo cabecalho {@code X-Chave-Interna}. */
public class ChaveInternaFilter extends OncePerRequestFilter {

    public static final String CABECALHO = "X-Chave-Interna";

    private final byte[] chave;

    public ChaveInternaFilter(String chave) {
        this.chave = chave.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/interno/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String recebida = request.getHeader(CABECALHO);
        // comparacao em tempo constante
        if (recebida != null && MessageDigest.isEqual(chave, recebida.getBytes(StandardCharsets.UTF_8))) {
            var autenticacao = new UsernamePasswordAuthenticationToken(
                    "interno", null, List.of(new SimpleGrantedAuthority("ROLE_INTERNO")));
            SecurityContextHolder.getContext().setAuthentication(autenticacao);
        }
        chain.doFilter(request, response);
    }
}
