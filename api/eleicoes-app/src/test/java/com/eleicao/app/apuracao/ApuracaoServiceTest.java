package com.eleicao.app.apuracao;

import com.eleicao.app.apuracao.ApuracaoDtos.ApuracaoResposta;
import com.eleicao.app.apuracao.ApuracaoDtos.CargoResultado;
import com.eleicao.app.apuracao.ApuracaoDtos.ResultadoResposta;
import com.eleicao.app.auth.UsuarioLogado;
import com.eleicao.app.candidato.Candidato;
import com.eleicao.app.candidato.CandidatoRepository;
import com.eleicao.app.candidato.TipoCandidato;
import com.eleicao.app.eleicao.Eleicao;
import com.eleicao.app.eleicao.EleicaoRepository;
import com.eleicao.app.eleicao.StatusEleicao;
import com.eleicao.app.erro.NegocioException;
import com.eleicao.app.integracao.UrnaClient;
import com.eleicao.app.integracao.UrnaClient.ContagemUrna;
import com.eleicao.app.usuario.Perfil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

/** Teste unitario da apuracao: visibilidade por perfil, ordenacao, vencedor e empate. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ApuracaoServiceTest {

    private static final Long ELEICAO = 1L;

    @Mock EleicaoRepository eleicoes;
    @Mock CandidatoRepository candidatos;
    @Mock UrnaClient urna;

    ApuracaoService servico;
    Eleicao eleicao;
    Candidato ana;      // presidente, 13
    Candidato beto;     // presidente, 22
    Candidato gil;      // governador, 45

    UsuarioLogado eleitor = new UsuarioLogado(100L, "e", null, Perfil.ELEITOR);

    @BeforeEach
    void preparar() {
        servico = new ApuracaoService(eleicoes, candidatos, urna);
        eleicao = new Eleicao(LocalDate.of(2030, 10, 6), 1, LocalTime.of(8, 0), LocalTime.of(17, 0));
        ReflectionTestUtils.setField(eleicao, "id", ELEICAO);
        ana = candidato(10L, "Ana", 13, TipoCandidato.PRESIDENTE);
        beto = candidato(11L, "Beto", 22, TipoCandidato.PRESIDENTE);
        gil = candidato(12L, "Gil", 45, TipoCandidato.GOVERNADOR);
        when(eleicoes.findById(ELEICAO)).thenReturn(java.util.Optional.of(eleicao));
        when(candidatos.listarDaEleicao(ELEICAO)).thenReturn(List.of(gil, beto, ana));
        for (Candidato c : List.of(ana, beto, gil)) {
            when(candidatos.buscarComEleicao(c.getId())).thenReturn(java.util.Optional.of(c));
        }
    }

    private Candidato candidato(Long id, String nome, int numero, TipoCandidato cargo) {
        Candidato c = new Candidato(nome, nome.toLowerCase(), "hash", numero, "PX", cargo, eleicao);
        ReflectionTestUtils.setField(c, "id", id);
        return c;
    }

    private void urnaComVotos(String status, Map<Long, Long> votos) {
        when(urna.contagem(ELEICAO)).thenReturn(new ContagemUrna(status, votos));
    }

    private static UsuarioLogado candidatoLogado(Candidato c) {
        return new UsuarioLogado(c.getId(), c.getLogin(), null, Perfil.CANDIDATO);
    }

    // ---------- acompanhamento ----------

    @Test
    void eleitorVeTodosOsCargosComVotosOrdenadosEZeroParaQuemNaoRecebeu() {
        eleicao.abrir();
        urnaComVotos("ABERTA", Map.of(11L, 7L, 10L, 3L));

        ApuracaoResposta r = servico.acompanhar(ELEICAO, eleitor);

        assertThat(r.parcial()).isTrue();
        assertThat(r.cargos()).extracting("cargo")
                .containsExactly(TipoCandidato.GOVERNADOR, TipoCandidato.PRESIDENTE);
        var presidente = r.cargos().get(1);
        assertThat(presidente.totalVotos()).isEqualTo(10);
        assertThat(presidente.candidatos()).extracting("nome").containsExactly("Beto", "Ana");
        assertThat(r.cargos().get(0).candidatos().get(0).votos()).isZero();
    }

    @Test
    void candidatoVeSomenteOCargoEmQueConcorre() {
        eleicao.abrir();
        urnaComVotos("ABERTA", Map.of(10L, 3L, 12L, 9L));

        ApuracaoResposta r = servico.acompanhar(ELEICAO, candidatoLogado(gil));

        assertThat(r.cargos()).hasSize(1);
        assertThat(r.cargos().get(0).cargo()).isEqualTo(TipoCandidato.GOVERNADOR);
        assertThat(r.cargos().get(0).candidatos()).extracting("nome").containsExactly("Gil");
    }

    @Test
    void candidatoDeOutraEleicaoNaoVeNada() {
        eleicao.abrir();
        urnaComVotos("ABERTA", Map.of());
        Eleicao outra = new Eleicao(LocalDate.of(2030, 10, 6), 1, LocalTime.of(8, 0), LocalTime.of(17, 0));
        ReflectionTestUtils.setField(outra, "id", 2L);
        Candidato forasteiro = new Candidato("Zé", "ze", "hash", 99, "PX", TipoCandidato.PRESIDENTE, outra);
        ReflectionTestUtils.setField(forasteiro, "id", 50L);
        when(candidatos.buscarComEleicao(50L)).thenReturn(java.util.Optional.of(forasteiro));

        assertThatThrownBy(() -> servico.acompanhar(ELEICAO, candidatoLogado(forasteiro)))
                .isInstanceOfSatisfying(NegocioException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
    }

    @Test
    void naoHaAcompanhamentoAntesDaAbertura() {
        assertThatThrownBy(() -> servico.acompanhar(ELEICAO, eleitor))
                .isInstanceOfSatisfying(NegocioException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.CONFLICT));
    }

    @Test
    void acompanhamentoDeEleicaoEncerradaNaoEParcial() {
        eleicao.abrir();
        eleicao.encerrar();
        urnaComVotos("ENCERRADA", Map.of());

        assertThat(servico.acompanhar(ELEICAO, eleitor).parcial()).isFalse();
    }

    @Test
    void eleicaoInexistenteRetorna404() {
        when(eleicoes.findById(99L)).thenReturn(java.util.Optional.empty());

        assertThatThrownBy(() -> servico.acompanhar(99L, eleitor))
                .isInstanceOfSatisfying(NegocioException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    void urnaForaDoArFazAApuracaoFalharSemEngolirOErro() {
        eleicao.abrir();
        when(urna.contagem(ELEICAO)).thenThrow(NegocioException.indisponivel("Urna indisponivel"));

        assertThatThrownBy(() -> servico.acompanhar(ELEICAO, eleitor))
                .isInstanceOfSatisfying(NegocioException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
    }

    // ---------- resultado final ----------

    @Test
    void resultadoSoDepoisDoEncerramento() {
        eleicao.abrir();

        assertThatThrownBy(() -> servico.resultado(ELEICAO, eleitor))
                .isInstanceOfSatisfying(NegocioException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.CONFLICT));
    }

    @Test
    void resultadoEsperaAUrnaConfirmarOEncerramento() {
        eleicao.abrir();
        eleicao.encerrar();
        urnaComVotos("ABERTA", Map.of(10L, 1L));

        assertThatThrownBy(() -> servico.resultado(ELEICAO, eleitor))
                .isInstanceOfSatisfying(NegocioException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.CONFLICT));
    }

    @Test
    void resultadoMostraOMaisVotadoDeCadaCargo() {
        eleicao.abrir();
        eleicao.encerrar();
        urnaComVotos("ENCERRADA", Map.of(10L, 5L, 11L, 8L, 12L, 2L));

        ResultadoResposta r = servico.resultado(ELEICAO, eleitor);

        CargoResultado governador = r.cargos().get(0);
        CargoResultado presidente = r.cargos().get(1);
        assertThat(governador.vencedor().nome()).isEqualTo("Gil");
        assertThat(presidente.vencedor().nome()).isEqualTo("Beto");
        assertThat(presidente.vencedor().votos()).isEqualTo(8);
        assertThat(presidente.totalVotos()).isEqualTo(13);
        assertThat(presidente.empate()).isFalse();
    }

    @Test
    void empateNoPrimeiroLugarNaoTemVencedor() {
        eleicao.abrir();
        eleicao.encerrar();
        urnaComVotos("ENCERRADA", Map.of(10L, 4L, 11L, 4L));

        CargoResultado presidente = servico.resultado(ELEICAO, eleitor).cargos().get(1);

        assertThat(presidente.empate()).isTrue();
        assertThat(presidente.vencedor()).isNull();
    }

    @Test
    void semNenhumVotoNaoHaVencedorNemEmpate() {
        eleicao.abrir();
        eleicao.encerrar();
        urnaComVotos("ENCERRADA", Map.of());

        CargoResultado presidente = servico.resultado(ELEICAO, eleitor).cargos().get(1);

        assertThat(presidente.vencedor()).isNull();
        assertThat(presidente.empate()).isFalse();
    }

    @Test
    void candidatoVeSoOResultadoDoSeuCargo() {
        eleicao.abrir();
        eleicao.encerrar();
        urnaComVotos("ENCERRADA", Map.of(10L, 5L, 12L, 2L));

        ResultadoResposta r = servico.resultado(ELEICAO, candidatoLogado(ana));

        assertThat(r.cargos()).hasSize(1);
        assertThat(r.cargos().get(0).cargo()).isEqualTo(TipoCandidato.PRESIDENTE);
        assertThat(r.status()).isEqualTo(StatusEleicao.ENCERRADA);
    }
}
