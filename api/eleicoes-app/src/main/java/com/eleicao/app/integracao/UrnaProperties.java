package com.eleicao.app.integracao;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("urna")
public record UrnaProperties(String url, String chaveInterna, int timeoutMs, Publicador publicador) {

    public record Publicador(boolean ativo, long intervaloMs, int lote) {
    }
}
