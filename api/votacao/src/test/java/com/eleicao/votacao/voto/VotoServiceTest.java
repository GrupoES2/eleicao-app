package com.eleicao.votacao.voto;

import com.eleicao.votacao.StatusEleicao;
import com.eleicao.votacao.TipoCandidato;
import com.eleicao.votacao.erro.NegocioException;
import com.eleicao.votacao.replica.CandidatoLocal;
import com.eleicao.votacao.replica.CandidatoLocalRepository;
import com.eleicao.votacao.replica.EleicaoLocal;
import com.eleicao.votacao.replica.EleicaoLocalRepository;
import com.eleicao.votacao.replica.EleitorApto;
import com.eleicao.votacao.replica.EleitorAptoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.HttpStatus;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Teste unitario das regras de votacao, com repositorios simulados. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class VotoServiceTest {

    private static final long ELEITOR = 7;
    private static final long ELEICAO = 1;
    private static final long CANDIDATO = 10;

    @Mock EleicaoLocalRepository eleicoes;
    @Mock EleitorAptoRepository eleitores;
    @Mock CandidatoLocalRepository candidatos;
    @Mock IntencaoVotoRepository intencoes;
    @Mock VotoRepository votos;
    @Mock ParticipacaoRepository participacoes;

    VotoService servico;

    @BeforeEach
    void preparar() {
        servico = new VotoService(eleicoes, eleitores, candidatos, intencoes, votos, participacoes);
        when(eleitores.findById(ELEITOR)).thenReturn(Optional.of(new EleitorApto(ELEITOR, false, Instant.now())));
        when(eleicoes.findById(ELEICAO)).thenReturn(Optional.of(new EleicaoLocal(ELEICAO, StatusEleicao.ABERTA, Instant.now())));
        CandidatoLocal candidato = new CandidatoLocal(CANDIDATO);
        candidato.preencher("Ana", 13, "PX", TipoCandidato.PRESIDENTE, ELEICAO, false, Instant.now());
        when(candidatos.findById(CANDIDATO)).thenReturn(Optional.of(candidato));
    }

    @Test
    void recusaEleitorNaoCadastradoNaUrna() {
        when(eleitores.findById(ELEITOR)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> servico.registrar(ELEITOR, ELEICAO, CANDIDATO))
                .isInstanceOfSatisfying(NegocioException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
    }

    @Test
    void recusaEleitorRemovido() {
        when(eleitores.findById(ELEITOR)).thenReturn(Optional.of(new EleitorApto(ELEITOR, true, Instant.now())));

        assertThatThrownBy(() -> servico.registrar(ELEITOR, ELEICAO, CANDIDATO))
                .isInstanceOfSatisfying(NegocioException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
    }

    @Test
    void recusaVotoComEleicaoAgendadaOuEncerrada() {
        for (StatusEleicao status : new StatusEleicao[]{StatusEleicao.AGENDADA, StatusEleicao.ENCERRADA}) {
            when(eleicoes.findById(ELEICAO)).thenReturn(Optional.of(new EleicaoLocal(ELEICAO, status, Instant.now())));

            assertThatThrownBy(() -> servico.registrar(ELEITOR, ELEICAO, CANDIDATO))
                    .isInstanceOfSatisfying(NegocioException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.CONFLICT));
            assertThatThrownBy(() -> servico.confirmar(ELEITOR, ELEICAO, CANDIDATO))
                    .isInstanceOfSatisfying(NegocioException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.CONFLICT));
        }
        verify(votos, never()).save(any());
    }

    @Test
    void recusaCandidatoDeOutraEleicao() {
        CandidatoLocal outro = new CandidatoLocal(99L);
        outro.preencher("Beto", 14, "PY", TipoCandidato.PRESIDENTE, 2L, false, Instant.now());
        when(candidatos.findById(99L)).thenReturn(Optional.of(outro));

        assertThatThrownBy(() -> servico.registrar(ELEITOR, ELEICAO, 99L))
                .isInstanceOfSatisfying(NegocioException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    void recusaSegundoVotoNoMesmoCargo() {
        when(participacoes.existsByEleitorIdAndEleicaoIdAndCargo(ELEITOR, ELEICAO, TipoCandidato.PRESIDENTE)).thenReturn(true);

        assertThatThrownBy(() -> servico.registrar(ELEITOR, ELEICAO, CANDIDATO))
                .isInstanceOfSatisfying(NegocioException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.CONFLICT));
        assertThatThrownBy(() -> servico.confirmar(ELEITOR, ELEICAO, CANDIDATO))
                .isInstanceOfSatisfying(NegocioException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.CONFLICT));
    }

    @Test
    void confirmarSemIntencaoNaoGravaNada() {
        when(intencoes.findByEleitorIdAndEleicaoIdAndCargo(ELEITOR, ELEICAO, TipoCandidato.PRESIDENTE))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> servico.confirmar(ELEITOR, ELEICAO, CANDIDATO))
                .isInstanceOfSatisfying(NegocioException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY));
        verify(votos, never()).save(any());
        verify(participacoes, never()).saveAndFlush(any());
    }

    @Test
    void confirmarComCandidatoDiferenteDaIntencaoNaoGravaNada() {
        when(intencoes.findByEleitorIdAndEleicaoIdAndCargo(ELEITOR, ELEICAO, TipoCandidato.PRESIDENTE))
                .thenReturn(Optional.of(new IntencaoVoto(ELEITOR, ELEICAO, 555L, TipoCandidato.PRESIDENTE)));

        assertThatThrownBy(() -> servico.confirmar(ELEITOR, ELEICAO, CANDIDATO))
                .isInstanceOfSatisfying(NegocioException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY));
        verify(votos, never()).save(any());
    }

    @Test
    void confirmarGravaVotoSemEleitorParticipacaoSemCandidatoEApagaAIntencao() {
        IntencaoVoto intencao = new IntencaoVoto(ELEITOR, ELEICAO, CANDIDATO, TipoCandidato.PRESIDENTE);
        when(intencoes.findByEleitorIdAndEleicaoIdAndCargo(ELEITOR, ELEICAO, TipoCandidato.PRESIDENTE))
                .thenReturn(Optional.of(intencao));

        var comprovante = servico.confirmar(ELEITOR, ELEICAO, CANDIDATO);

        ArgumentCaptor<Voto> voto = ArgumentCaptor.forClass(Voto.class);
        ArgumentCaptor<Participacao> participacao = ArgumentCaptor.forClass(Participacao.class);
        verify(votos).save(voto.capture());
        verify(participacoes).saveAndFlush(participacao.capture());
        verify(intencoes).delete(intencao);

        assertThat(voto.getValue().getCandidatoId()).isEqualTo(CANDIDATO);
        assertThat(voto.getValue().getEleicaoId()).isEqualTo(ELEICAO);
        assertThat(participacao.getValue().getEleitorId()).isEqualTo(ELEITOR);
        assertThat(participacao.getValue().getCargo()).isEqualTo(TipoCandidato.PRESIDENTE);
        // ids aleatorios e diferentes: nada liga uma linha a outra
        assertThat(voto.getValue().getId()).isNotEqualTo(participacao.getValue().getId());
        assertThat(comprovante.confirmado()).isTrue();
    }

    @Test
    void registrarDeNovoTrocaOCandidatoDaIntencao() {
        IntencaoVoto existente = new IntencaoVoto(ELEITOR, ELEICAO, 555L, TipoCandidato.PRESIDENTE);
        when(intencoes.findByEleitorIdAndEleicaoIdAndCargo(ELEITOR, ELEICAO, TipoCandidato.PRESIDENTE))
                .thenReturn(Optional.of(existente));

        servico.registrar(ELEITOR, ELEICAO, CANDIDATO);

        assertThat(existente.getCandidatoId()).isEqualTo(CANDIDATO);
        verify(intencoes, never()).save(any());
    }
}
