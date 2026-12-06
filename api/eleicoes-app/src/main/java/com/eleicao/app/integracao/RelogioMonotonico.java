package com.eleicao.app.integracao;

import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

/**
 * Relogio que nunca repete nem volta. A urna so aceita um evento se {@code ocorridoEm} for estritamente
 * posterior ao da copia, entao dois eventos no mesmo instante fariam o segundo ser descartado.
 */
@Component
public class RelogioMonotonico {

    private final Clock relogio;
    private Instant ultimo = Instant.EPOCH;

    public RelogioMonotonico(Clock relogio) {
        this.relogio = relogio;
    }

    public synchronized Instant agora() {
        Instant agora = relogio.instant().truncatedTo(ChronoUnit.MICROS);
        if (!agora.isAfter(ultimo)) {
            agora = ultimo.plus(1, ChronoUnit.MICROS);
        }
        ultimo = agora;
        return agora;
    }
}
