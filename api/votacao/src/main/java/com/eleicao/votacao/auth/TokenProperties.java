package com.eleicao.votacao.auth;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Segredo HMAC compartilhado com o monolito, que e quem emite o token. */
@ConfigurationProperties("token")
public record TokenProperties(String segredo) {
}
