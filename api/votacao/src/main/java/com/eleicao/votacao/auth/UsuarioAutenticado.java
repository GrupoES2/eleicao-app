package com.eleicao.votacao.auth;

/** Identidade extraida do token: id do usuario e perfil (CHEFE, ELEITOR ou CANDIDATO). */
public record UsuarioAutenticado(long id, String perfil) {
}
