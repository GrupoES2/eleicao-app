package com.eleicao.app.usuario;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record PerfilAtualizacaoRequest(
        @NotBlank(message = "nome e obrigatorio") String nome,
        @NotBlank(message = "login e obrigatorio")
        @Size(min = 3, max = 60, message = "login deve ter de 3 a 60 caracteres") String login,
        @Pattern(regexp = "^$|^.{3,100}$", message = "senha deve ter de 3 a 100 caracteres") String senha) {
}