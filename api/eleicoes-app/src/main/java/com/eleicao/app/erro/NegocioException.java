package com.eleicao.app.erro;

import org.springframework.http.HttpStatus;

/** Violacao de regra de negocio, ja com o status HTTP que deve ser devolvido. */
public class NegocioException extends RuntimeException {

    private final HttpStatus status;

    public NegocioException(HttpStatus status, String mensagem) {
        super(mensagem);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public static NegocioException naoEncontrado(String mensagem) {
        return new NegocioException(HttpStatus.NOT_FOUND, mensagem);
    }

    public static NegocioException conflito(String mensagem) {
        return new NegocioException(HttpStatus.CONFLICT, mensagem);
    }

    public static NegocioException proibido(String mensagem) {
        return new NegocioException(HttpStatus.FORBIDDEN, mensagem);
    }

    public static NegocioException naoAutenticado(String mensagem) {
        return new NegocioException(HttpStatus.UNAUTHORIZED, mensagem);
    }

    public static NegocioException indisponivel(String mensagem) {
        return new NegocioException(HttpStatus.SERVICE_UNAVAILABLE, mensagem);
    }
}
