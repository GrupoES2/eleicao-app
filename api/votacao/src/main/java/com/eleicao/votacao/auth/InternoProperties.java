package com.eleicao.votacao.auth;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Chave de maquina usada pelo monolito na API interna. */
@ConfigurationProperties("interno")
public record InternoProperties(String chave) {
}
