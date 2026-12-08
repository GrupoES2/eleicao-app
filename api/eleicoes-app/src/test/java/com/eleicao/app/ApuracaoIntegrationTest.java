package com.eleicao.app;

import com.eleicao.app.erro.NegocioException;
import com.eleicao.app.integracao.EventoUrnaRepository;
import com.eleicao.app.integracao.TipoEvento;
import com.eleicao.app.integracao.UrnaClient;
import com.eleicao.app.integracao.UrnaClient.ContagemUrna;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;

import static com.eleicao.app.ApiTestSupport.bearer;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Teste de integracao da apuracao e da exclusao de candidato, com a urna simulada: o que interessa aqui e
 * o que o cadastro faz com as respostas dela (votos, situacao, indisponibilidade).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ApuracaoIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired EventoUrnaRepository eventos;
    @MockBean UrnaClient urna;

    ApiTestSupport api;
    String chefe;
    long eleicao;
    long presidenteA;
    long presidenteB;
    long governador;
    String eleitor;
    String candidatoPresidente;
    String candidatoGovernador;
    long outraEleicao;
    String candidatoDeOutraEleicao;

    @BeforeEach
    void cenario() throws Exception {
        api = new ApiTestSupport(mvc, mapper);
        chefe = api.tokenChefe();
        // faixa propria (2.000.000+) para os logins nao colidirem com os de outras classes de teste
        long n = 2_000_000 + ApiTestSupport.proximo() * 10;

        eleicao = api.criarEleicao(chefe);
        presidenteA = api.criarCandidato(chefe, n, eleicao, "PRESIDENTE", 13);
        presidenteB = api.criarCandidato(chefe, n + 1, eleicao, "PRESIDENTE", 22);
        governador = api.criarCandidato(chefe, n + 2, eleicao, "GOVERNADOR", 45);
        api.criarEleitor(chefe, n);
        eleitor = api.token("eleitor-" + n, "senha-" + n);
        candidatoPresidente = api.token("cand-" + n, "senha-" + n);
        candidatoGovernador = api.token("cand-" + (n + 2), "senha-" + (n + 2));

        outraEleicao = api.criarEleicao(chefe);
        api.criarCandidato(chefe, n + 3, outraEleicao, "PRESIDENTE", 99);
        candidatoDeOutraEleicao = api.token("cand-" + (n + 3), "senha-" + (n + 3));
    }

    private void urnaDiz(String status, Map<Long, Long> votos) {
        when(urna.contagem(eleicao)).thenReturn(new ContagemUrna(status, votos));
    }

    // ---------- acompanhamento ----------

    @Test
    void naoHaAcompanhamentoComAEleicaoAgendada() throws Exception {
        mvc.perform(get("/eleicoes/" + eleicao + "/apuracao").header("Authorization", bearer(eleitor)))
                .andExpect(status().isConflict());
    }

    @Test
    void eleitorAcompanhaTodosOsCargosEmTempoReal() throws Exception {
        api.abrir(chefe, eleicao);
        urnaDiz("ABERTA", Map.of(presidenteA, 2L));

        JsonNode antes = api.corpo(mvc.perform(get("/eleicoes/" + eleicao + "/apuracao").header("Authorization", bearer(eleitor)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.parcial").value(true)));
        assertThat(antes.get("cargos")).hasSize(2);

        // chega mais um voto na urna: a proxima consulta ja reflete
        urnaDiz("ABERTA", Map.of(presidenteA, 2L, presidenteB, 5L));
        mvc.perform(get("/eleicoes/" + eleicao + "/apuracao").header("Authorization", bearer(eleitor)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cargos[1].cargo").value("PRESIDENTE"))
                .andExpect(jsonPath("$.cargos[1].totalVotos").value(7))
                .andExpect(jsonPath("$.cargos[1].candidatos[0].votos").value(5))
                .andExpect(jsonPath("$.cargos[1].candidatos[0].candidatoId").value(presidenteB))
                .andExpect(jsonPath("$.cargos[1].candidatos[1].votos").value(2));
    }

    @Test
    void candidatoAcompanhaSomenteOCargoEmQueConcorre() throws Exception {
        api.abrir(chefe, eleicao);
        urnaDiz("ABERTA", Map.of(presidenteA, 2L, governador, 9L));

        mvc.perform(get("/eleicoes/" + eleicao + "/apuracao").header("Authorization", bearer(candidatoGovernador)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cargos.length()").value(1))
                .andExpect(jsonPath("$.cargos[0].cargo").value("GOVERNADOR"))
                .andExpect(jsonPath("$.cargos[0].candidatos[0].votos").value(9));
        mvc.perform(get("/eleicoes/" + eleicao + "/apuracao").header("Authorization", bearer(candidatoPresidente)))
                .andExpect(jsonPath("$.cargos.length()").value(1))
                .andExpect(jsonPath("$.cargos[0].cargo").value("PRESIDENTE"));
    }

    @Test
    void candidatoDeOutraEleicaoNaoAcompanha() throws Exception {
        api.abrir(chefe, eleicao);
        urnaDiz("ABERTA", Map.of());

        mvc.perform(get("/eleicoes/" + eleicao + "/apuracao").header("Authorization", bearer(candidatoDeOutraEleicao)))
                .andExpect(status().isForbidden());
    }

    @Test
    void apuracaoExigeAutenticacao() throws Exception {
        mvc.perform(get("/eleicoes/" + eleicao + "/apuracao")).andExpect(status().isUnauthorized());
        mvc.perform(get("/eleicoes/" + eleicao + "/resultado")).andExpect(status().isUnauthorized());
    }

    @Test
    void urnaForaDoArDeixaAApuracaoIndisponivelSemDerrubarOCadastro() throws Exception {
        api.abrir(chefe, eleicao);
        when(urna.contagem(eleicao)).thenThrow(NegocioException.indisponivel("Urna indisponivel"));

        mvc.perform(get("/eleicoes/" + eleicao + "/apuracao").header("Authorization", bearer(eleitor)))
                .andExpect(status().isServiceUnavailable());
        // o cadastro continua respondendo
        mvc.perform(get("/eleicoes/" + eleicao).header("Authorization", bearer(eleitor))).andExpect(status().isOk());
    }

    // ---------- resultado ----------

    @Test
    void resultadoSoDepoisDoEncerramento() throws Exception {
        mvc.perform(get("/eleicoes/" + eleicao + "/resultado").header("Authorization", bearer(eleitor)))
                .andExpect(status().isConflict());
        api.abrir(chefe, eleicao);
        urnaDiz("ABERTA", Map.of(presidenteA, 1L));
        mvc.perform(get("/eleicoes/" + eleicao + "/resultado").header("Authorization", bearer(eleitor)))
                .andExpect(status().isConflict());
    }

    @Test
    void resultadoFinalTrazOMaisVotadoDeCadaCargo() throws Exception {
        api.abrir(chefe, eleicao);
        api.encerrar(chefe, eleicao);
        urnaDiz("ENCERRADA", Map.of(presidenteA, 3L, presidenteB, 8L, governador, 4L));

        mvc.perform(get("/eleicoes/" + eleicao + "/resultado").header("Authorization", bearer(eleitor)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ENCERRADA"))
                .andExpect(jsonPath("$.cargos[0].cargo").value("GOVERNADOR"))
                .andExpect(jsonPath("$.cargos[0].vencedor.votos").value(4))
                .andExpect(jsonPath("$.cargos[1].cargo").value("PRESIDENTE"))
                .andExpect(jsonPath("$.cargos[1].vencedor.candidatoId").value(presidenteB))
                .andExpect(jsonPath("$.cargos[1].vencedor.votos").value(8))
                .andExpect(jsonPath("$.cargos[1].totalVotos").value(11))
                .andExpect(jsonPath("$.cargos[1].empate").value(false));
    }

    @Test
    void resultadoEsperaAUrnaConfirmarOEncerramento() throws Exception {
        api.abrir(chefe, eleicao);
        api.encerrar(chefe, eleicao);
        urnaDiz("ABERTA", Map.of(presidenteA, 3L)); // o evento de encerramento ainda nao chegou na urna

        mvc.perform(get("/eleicoes/" + eleicao + "/resultado").header("Authorization", bearer(eleitor)))
                .andExpect(status().isConflict());
    }

    // ---------- exclusao de candidato ----------

    @Test
    void candidatoSemVotosEExcluidoEARemocaoViraEvento() throws Exception {
        when(urna.candidatoPossuiVotos(presidenteB)).thenReturn(false);

        mvc.perform(delete("/candidatos/" + presidenteB).header("Authorization", bearer(chefe)))
                .andExpect(status().isNoContent());

        mvc.perform(get("/candidatos/" + presidenteB).header("Authorization", bearer(chefe))).andExpect(status().isNotFound());
        assertThat(eventos.findAll()).anyMatch(e -> e.getTipo() == TipoEvento.CANDIDATO_REMOVIDO
                && e.getEntidadeId() == presidenteB);
    }

    @Test
    void candidatoQueJaRecebeuVotoNaoEExcluido() throws Exception {
        when(urna.candidatoPossuiVotos(presidenteA)).thenReturn(true);

        mvc.perform(delete("/candidatos/" + presidenteA).header("Authorization", bearer(chefe)))
                .andExpect(status().isConflict());

        mvc.perform(get("/candidatos/" + presidenteA).header("Authorization", bearer(chefe))).andExpect(status().isOk());
    }

    @Test
    void candidatoDeEleicaoEncerradaNaoEExcluido() throws Exception {
        api.abrir(chefe, eleicao);
        api.encerrar(chefe, eleicao);
        when(urna.candidatoPossuiVotos(presidenteB)).thenReturn(false);

        mvc.perform(delete("/candidatos/" + presidenteB).header("Authorization", bearer(chefe)))
                .andExpect(status().isConflict());
    }

    @Test
    void urnaSemRespostaRecusaAExclusao() throws Exception {
        when(urna.candidatoPossuiVotos(presidenteB)).thenThrow(NegocioException.indisponivel("Urna indisponivel"));

        mvc.perform(delete("/candidatos/" + presidenteB).header("Authorization", bearer(chefe)))
                .andExpect(status().isServiceUnavailable());

        mvc.perform(get("/candidatos/" + presidenteB).header("Authorization", bearer(chefe))).andExpect(status().isOk());
    }
}
