package com.eleicao.app.integracao;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

/** A urna descarta evento que nao seja estritamente posterior; o relogio nunca pode repetir nem voltar. */
class RelogioMonotonicoTest {

    @Test
    void relogioParadoAindaDevolveInstantesCrescentes() {
        RelogioMonotonico relogio = new RelogioMonotonico(Clock.fixed(Instant.parse("2030-01-01T00:00:00Z"), ZoneOffset.UTC));

        Instant primeiro = relogio.agora();
        Instant segundo = relogio.agora();
        Instant terceiro = relogio.agora();

        assertThat(segundo).isAfter(primeiro);
        assertThat(terceiro).isAfter(segundo);
    }

    @Test
    void relogioQueVoltaNaoFazOInstanteVoltar() {
        var relogio = new RelogioMonotonico(new Clock() {
            private int chamada = 0;

            @Override
            public java.time.ZoneId getZone() {
                return ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(java.time.ZoneId zone) {
                return this;
            }

            @Override
            public Instant instant() {
                // a segunda leitura volta 10 segundos no tempo
                return Instant.parse("2030-01-01T00:00:10Z").minusSeconds(chamada++ == 0 ? 0 : 10);
            }
        });

        Instant primeiro = relogio.agora();
        Instant segundo = relogio.agora();

        assertThat(segundo).isAfter(primeiro);
    }

    @Test
    void relogioQueAvancaUsaAHoraReal() {
        Instant hora = Instant.parse("2030-01-01T00:00:00Z");
        RelogioMonotonico relogio = new RelogioMonotonico(Clock.fixed(hora, ZoneOffset.UTC));

        assertThat(relogio.agora()).isEqualTo(hora);
    }
}
