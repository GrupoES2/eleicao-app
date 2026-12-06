package com.eleicao.app.eleicao;

import com.eleicao.app.erro.NegocioException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.time.LocalDate;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Teste unitario do ciclo de vida da eleicao (AGENDADA, ABERTA, ENCERRADA), sem Spring. */
class EleicaoTest {

    private Eleicao nova() {
        return new Eleicao(LocalDate.of(2030, 10, 6), 1, LocalTime.of(8, 0), LocalTime.of(17, 0));
    }

    @Test
    void nasceAgendada() {
        assertThat(nova().getStatus()).isEqualTo(StatusEleicao.AGENDADA);
    }

    @Test
    void seguePorAgendadaAbertaEncerrada() {
        Eleicao e = nova();

        e.abrir();
        assertThat(e.getStatus()).isEqualTo(StatusEleicao.ABERTA);

        e.encerrar();
        assertThat(e.getStatus()).isEqualTo(StatusEleicao.ENCERRADA);
    }

    @Test
    void naoAbreDuasVezesNemDepoisDeEncerrada() {
        Eleicao e = nova();
        e.abrir();

        assertThatThrownBy(e::abrir).isInstanceOf(NegocioException.class);
        e.encerrar();
        assertThatThrownBy(e::abrir).isInstanceOf(NegocioException.class);
    }

    @Test
    void soEncerraSeEstiverAberta() {
        Eleicao e = nova();

        assertThatThrownBy(e::encerrar)
                .isInstanceOfSatisfying(NegocioException.class, ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.CONFLICT));
        e.abrir();
        e.encerrar();
        assertThatThrownBy(e::encerrar).isInstanceOf(NegocioException.class);
    }

    @Test
    void naoPermiteAlterarPeriodoDepoisDeAberta() {
        Eleicao e = nova();
        e.abrir();

        assertThatThrownBy(() -> e.definirPeriodo(LocalDate.of(2031, 1, 1), 2, LocalTime.of(9, 0), LocalTime.of(10, 0)))
                .isInstanceOf(NegocioException.class);
    }

    @Test
    void permiteAlterarPeriodoEnquantoAgendada() {
        Eleicao e = nova();

        e.definirPeriodo(LocalDate.of(2031, 1, 1), 2, LocalTime.of(9, 0), LocalTime.of(10, 0));

        assertThat(e.getTurno()).isEqualTo(2);
        assertThat(e.getData()).isEqualTo(LocalDate.of(2031, 1, 1));
    }

    @Test
    void encerramentoDeveSerPosteriorAAbertura() {
        assertThatThrownBy(() -> new Eleicao(LocalDate.of(2030, 10, 6), 1, LocalTime.of(17, 0), LocalTime.of(8, 0)))
                .isInstanceOfSatisfying(NegocioException.class, ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
        assertThatThrownBy(() -> new Eleicao(LocalDate.of(2030, 10, 6), 1, LocalTime.of(8, 0), LocalTime.of(8, 0)))
                .isInstanceOf(NegocioException.class);
    }
}
