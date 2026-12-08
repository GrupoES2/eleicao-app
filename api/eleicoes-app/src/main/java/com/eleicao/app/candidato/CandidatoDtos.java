package com.eleicao.app.candidato;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public final class CandidatoDtos {

    private CandidatoDtos() {
    }

    /** Na criacao a senha e obrigatoria; na alteracao, vazia significa manter a atual. */
    public record CandidatoRequest(
            @Schema(example = "Ana Lima") @NotBlank(message = "nome e obrigatorio") String nome,
            @Schema(example = "ana") @NotBlank(message = "login e obrigatorio") @Size(min = 3, max = 60, message = "login deve ter de 3 a 60 caracteres") String login,
            @Schema(example = "ana123", description = "Obrigatoria no cadastro; vazia na alteracao mantem a atual") @Pattern(regexp = "^$|^.{3,100}$", message = "senha deve ter de 3 a 100 caracteres") String senha,
            @Schema(example = "13", description = "Unico por cargo e eleicao") @NotNull(message = "numero e obrigatorio") @Positive(message = "numero deve ser positivo") @Max(value = 99999, message = "numero deve ter no maximo 5 digitos") Integer numero,
            @Schema(example = "PX") @NotBlank(message = "partido e obrigatorio") String partido,
            @Schema(example = "PRESIDENTE") @NotNull(message = "cargo e obrigatorio") TipoCandidato cargo,
            @Schema(example = "1", description = "Id de uma eleicao AGENDADA") @NotNull(message = "eleicaoId e obrigatorio") Long eleicaoId) {
    }

    public record CandidatoResponse(Long id, String nome, String login, int numero, String partido,
                                    TipoCandidato cargo, Long eleicaoId) {

        static CandidatoResponse de(Candidato c) {
            return new CandidatoResponse(c.getId(), c.getNome(), c.getLogin(), c.getNumero(), c.getPartido(),
                    c.getCargo(), c.getEleicao().getId());
        }
    }
}
