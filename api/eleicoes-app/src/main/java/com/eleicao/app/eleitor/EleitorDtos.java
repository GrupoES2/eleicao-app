package com.eleicao.app.eleitor;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class EleitorDtos {

    private EleitorDtos() {
    }

    /** Na criacao a senha e obrigatoria; na alteracao, vazia significa manter a atual. */
    public record EleitorRequest(
            @Schema(example = "Maria Souza") @NotBlank(message = "nome e obrigatorio") String nome,
            @Schema(example = "maria") @NotBlank(message = "login e obrigatorio") @Size(min = 3, max = 60, message = "login deve ter de 3 a 60 caracteres") String login,
            @Schema(example = "maria123", description = "Obrigatoria no cadastro; vazia na alteracao mantem a atual") @Pattern(regexp = "^$|^.{3,100}$", message = "senha deve ter de 3 a 100 caracteres") String senha,
            @Schema(example = "123456789012", description = "12 digitos") @NotBlank(message = "tituloEleitor e obrigatorio") @Pattern(regexp = "\\d{12}", message = "tituloEleitor deve ter 12 digitos") String tituloEleitor) {
    }

    public record EleitorResponse(Long id, String nome, String login, String tituloEleitor) {

        static EleitorResponse de(Eleitor e) {
            return new EleitorResponse(e.getId(), e.getNome(), e.getLogin(), e.getTituloEleitor());
        }
    }
}
