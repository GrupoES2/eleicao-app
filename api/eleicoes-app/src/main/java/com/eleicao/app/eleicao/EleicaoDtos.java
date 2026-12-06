package com.eleicao.app.eleicao;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.time.LocalTime;

public final class EleicaoDtos {

    private EleicaoDtos() {
    }

    public record EleicaoRequest(
            @Schema(example = "2030-10-06") @NotNull(message = "data e obrigatoria") LocalDate data,
            @Schema(example = "1", description = "1 ou 2") @NotNull(message = "turno e obrigatorio") @Min(value = 1, message = "turno deve ser 1 ou 2") @Max(value = 2, message = "turno deve ser 1 ou 2") Integer turno,
            @Schema(type = "string", example = "08:00") @NotNull(message = "horarioAbertura e obrigatorio") LocalTime horarioAbertura,
            @Schema(type = "string", example = "17:00") @NotNull(message = "horarioEncerramento e obrigatorio") LocalTime horarioEncerramento) {
    }

    public record EleicaoResponse(Long id, LocalDate data, int turno, LocalTime horarioAbertura,
                                  LocalTime horarioEncerramento, StatusEleicao status) {

        static EleicaoResponse de(Eleicao e) {
            return new EleicaoResponse(e.getId(), e.getData(), e.getTurno(), e.getHorarioAbertura(),
                    e.getHorarioEncerramento(), e.getStatus());
        }
    }
}
