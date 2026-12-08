package com.eleicao.app.auth;

import com.eleicao.app.usuario.Perfil;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

import java.time.Instant;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record LoginRequest(
            @Schema(example = "chefe") @NotBlank(message = "login e obrigatorio") String login,
            @Schema(example = "chefe123") @NotBlank(message = "senha e obrigatoria") String senha) {
    }

    public record UsuarioResumo(Long id, String nome, Perfil perfil) {
    }

    /** O token vale ate {@code expiraEm}. Enviar em {@code Authorization: Bearer <token>}. */
    public record LoginResponse(String token, String tipo, Instant expiraEm, UsuarioResumo usuario) {
    }
}
