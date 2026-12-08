package com.eleicao.app.integracao;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Teste unitario da fila de eventos: ordem, lote e parada na primeira falha. */
@ExtendWith(MockitoExtension.class)
class PublicadorEventosTest {

    private static final Instant T = Instant.parse("2030-01-01T00:00:00Z");

    @Mock EventoUrnaRepository eventos;
    @Mock UrnaClient urna;

    PublicadorEventos publicador;

    @BeforeEach
    void preparar() {
        publicador = com(true);
    }

    private PublicadorEventos com(boolean ativo) {
        return new PublicadorEventos(eventos, urna,
                new UrnaProperties("http://urna", "chave", 500, new UrnaProperties.Publicador(ativo, 2000, 20)));
    }

    private EventoUrna evento(TipoEvento tipo, long entidade) {
        return new EventoUrna(tipo, entidade, "{}", T);
    }

    @Test
    void entregaEmOrdemEMarcaComoPublicado() {
        EventoUrna a = evento(TipoEvento.ELEICAO_ATUALIZADA, 1);
        EventoUrna b = evento(TipoEvento.CANDIDATO_ATUALIZADO, 2);
        when(eventos.findByPublicadoFalseOrderByIdAsc(PageRequest.of(0, 20))).thenReturn(List.of(a, b));
        when(urna.enviar(any(), any(), any(), any())).thenReturn(true);

        int entregues = publicador.publicarPendentes();

        assertThat(entregues).isEqualTo(2);
        assertThat(a.isPublicado()).isTrue();
        assertThat(b.isPublicado()).isTrue();
        InOrder ordem = inOrder(urna);
        ordem.verify(urna).enviar(eq(TipoEvento.ELEICAO_ATUALIZADA), eq(1L), any(), any());
        ordem.verify(urna).enviar(eq(TipoEvento.CANDIDATO_ATUALIZADO), eq(2L), any(), any());
    }

    @Test
    void falhaInterrompeOLoteEOEventoContinuaNaFila() {
        EventoUrna a = evento(TipoEvento.ELEICAO_ATUALIZADA, 1);
        EventoUrna b = evento(TipoEvento.CANDIDATO_ATUALIZADO, 2);
        EventoUrna c = evento(TipoEvento.ELEITOR_ATUALIZADO, 3);
        when(eventos.findByPublicadoFalseOrderByIdAsc(any())).thenReturn(List.of(a, b, c));
        when(urna.enviar(eq(TipoEvento.ELEICAO_ATUALIZADA), any(), any(), any())).thenReturn(true);
        when(urna.enviar(eq(TipoEvento.CANDIDATO_ATUALIZADO), any(), any(), any())).thenReturn(false);

        int entregues = publicador.publicarPendentes();

        assertThat(entregues).isEqualTo(1);
        assertThat(a.isPublicado()).isTrue();
        assertThat(b.isPublicado()).isFalse();
        assertThat(c.isPublicado()).isFalse();
        // o terceiro nem foi tentado: nenhum evento passa na frente de um que falhou
        verify(urna, never()).enviar(eq(TipoEvento.ELEITOR_ATUALIZADO), any(), any(), any());
        verify(eventos, never()).save(b);
    }

    @Test
    void filaVaziaNaoChamaAUrna() {
        when(eventos.findByPublicadoFalseOrderByIdAsc(any())).thenReturn(List.of());

        assertThat(publicador.publicarPendentes()).isZero();
        verifyNoInteractions(urna);
    }

    @Test
    void cicloDesligadoNaoLeNemEnvia() {
        com(false).ciclo();

        verifyNoInteractions(eventos, urna);
    }

    @Test
    void cicloLigadoEntregaOLote() {
        when(eventos.findByPublicadoFalseOrderByIdAsc(any())).thenReturn(List.of());

        publicador.ciclo();

        verify(eventos).findByPublicadoFalseOrderByIdAsc(PageRequest.of(0, 20));
    }
}
