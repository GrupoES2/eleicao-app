package com.eleicao.app.auth;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Segredo HMAC (o mesmo da urna) e validade do token em horas. */
@ConfigurationProperties("token")
public record TokenProperties(String segredo, int validadeHoras) {
}
