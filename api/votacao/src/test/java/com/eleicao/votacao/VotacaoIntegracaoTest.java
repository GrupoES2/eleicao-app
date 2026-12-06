package com.eleicao.votacao;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Teste de integracao: urna inteira (seguranca, controllers, JPA e banco H2) exercitada por HTTP.
 * Cada teste usa ids proprios, entao os testes nao dependem da ordem de execucao.
 */
@SpringBootTest
@AutoConfigureMockMvc
class VotacaoIntegracaoTest {

    private static final AtomicLong PROXIMO_ID = new AtomicLong(1000);
    private static final AtomicLong RELOGIO = new AtomicLong(System.currentTimeMillis() * 1000);

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Value("${token.segredo}") String segredo;
    @Value("${interno.chave}") String chaveInterna;

    long eleicao;
    long eleitor;
    long presidenteA;
    long presidenteB;
    long governador;

    @BeforeEach
    void cenario() throws Exception {
        long base = PROXIMO_ID.getAndAdd(10);
        eleicao = base;
        eleitor = base + 1;
        presidenteA = base + 2;
        presidenteB = base + 3;
        governador = base + 4;
        eleicao("AGENDADA");
        candidato(presidenteA, "Ana", 13, "PRESIDENTE", "AGENDADA");
        candidato(presidenteB, "Beto", 22, "PRESIDENTE", "AGENDADA");
        candidato(governador, "Gil", 45, "GOVERNADOR", "AGENDADA");
        interno(put("/interno/eleitores/" + eleitor).contentType(MediaType.APPLICATION_JSON)
                .content("{\"ocorridoEm\":\"" + agora() + "\"}")).andExpect(status().isOk());
    }

    // ---------- cedula ----------

    @Test
    void cedulaSoSaiComEleicaoAberta() throws Exception {
        mvc.perform(cedula(eleitor)).andExpect(status().isConflict());

        abrir();

        mvc.perform(cedula(eleitor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3));
        mvc.perform(get("/eleicoes/" + eleicao + "/candidatos?cargo=GOVERNADOR").header("Authorization", bearer(eleitor, "ELEITOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].nome").value("Gil"));
    }

    // ---------- fluxo de voto ----------

    @Test
    void fluxoCompletoGravaVotoSemLigarloAoEleitor() throws Exception {
        abrir();

        votar("/votos", eleitor, presidenteA).andExpect(status().isCreated())
                .andExpect(jsonPath("$.confirmado").value(false))
                .andExpect(jsonPath("$.candidato.nome").value("Ana"));
        votar("/votos/confirmacao", eleitor, presidenteA).andExpect(status().isCreated())
                .andExpect(jsonPath("$.confirmado").value(true))
                .andExpect(jsonPath("$.cargo").value("PRESIDENTE"));

        // sigilo: a tabela de votos nao tem coluna de eleitor, e a de participacao nao tem de candidato
        assertThat(colunas("VOTO")).noneMatch(c -> c.contains("ELEITOR"));
        assertThat(colunas("PARTICIPACAO")).noneMatch(c -> c.contains("CANDIDATO"));
        // a intencao (unico lugar com os dois) some ao confirmar
        Integer sobras = jdbc.queryForObject("select count(*) from intencao_voto where eleitor_id = ?", Integer.class, eleitor);
        assertThat(sobras).isZero();
        Integer votos = jdbc.queryForObject("select count(*) from voto where eleicao_id = ?", Integer.class, eleicao);
        assertThat(votos).isEqualTo(1);

        mvc.perform(get("/eleicoes/" + eleicao + "/participacao").header("Authorization", bearer(eleitor, "ELEITOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cargosVotados[0]").value("PRESIDENTE"));
    }

    @Test
    void eleitorNaoVotaDuasVezesNoMesmoCargo() throws Exception {
        abrir();
        votar("/votos", eleitor, presidenteA).andExpect(status().isCreated());
        votar("/votos/confirmacao", eleitor, presidenteA).andExpect(status().isCreated());

        // mesmo candidato, outro candidato do mesmo cargo, e nova confirmacao: tudo recusado
        votar("/votos", eleitor, presidenteB).andExpect(status().isConflict());
        votar("/votos", eleitor, presidenteA).andExpect(status().isConflict());
        votar("/votos/confirmacao", eleitor, presidenteB).andExpect(status().isConflict());

        Integer votos = jdbc.queryForObject("select count(*) from voto where eleicao_id = ?", Integer.class, eleicao);
        assertThat(votos).isEqualTo(1);
    }

    @Test
    void eleitorVotaUmaVezEmCadaCargo() throws Exception {
        abrir();
        votar("/votos", eleitor, presidenteA).andExpect(status().isCreated());
        votar("/votos/confirmacao", eleitor, presidenteA).andExpect(status().isCreated());
        votar("/votos", eleitor, governador).andExpect(status().isCreated());
        votar("/votos/confirmacao", eleitor, governador).andExpect(status().isCreated());

        Integer votos = jdbc.queryForObject("select count(*) from voto where eleicao_id = ?", Integer.class, eleicao);
        assertThat(votos).isEqualTo(2);
    }

    @Test
    void registrarDeNovoTrocaOCandidatoAntesDeConfirmar() throws Exception {
        abrir();
        votar("/votos", eleitor, presidenteA).andExpect(status().isCreated());
        votar("/votos", eleitor, presidenteB).andExpect(status().isCreated());

        // a intencao agora e do candidato B: confirmar o A nao vale
        votar("/votos/confirmacao", eleitor, presidenteA).andExpect(status().isUnprocessableEntity());
        votar("/votos/confirmacao", eleitor, presidenteB).andExpect(status().isCreated());

        Long candidatoDoVoto = jdbc.queryForObject("select candidato_id from voto where eleicao_id = ?", Long.class, eleicao);
        assertThat(candidatoDoVoto).isEqualTo(presidenteB);
    }

    @Test
    void confirmarSemRegistrarERecusado() throws Exception {
        abrir();

        votar("/votos/confirmacao", eleitor, presidenteA).andExpect(status().isUnprocessableEntity());

        Integer votos = jdbc.queryForObject("select count(*) from voto where eleicao_id = ?", Integer.class, eleicao);
        assertThat(votos).isZero();
    }

    @Test
    void votoConfirmadoNaoPodeSerAlterado() throws Exception {
        abrir();
        votar("/votos", eleitor, presidenteA).andExpect(status().isCreated());
        votar("/votos/confirmacao", eleitor, presidenteA).andExpect(status().isCreated());

        // nao existe rota para trocar ou apagar voto
        mvc.perform(put("/eleicoes/" + eleicao + "/votos").header("Authorization", bearer(eleitor, "ELEITOR"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"candidatoId\":" + presidenteB + "}"))
                .andExpect(status().is4xxClientError());
        mvc.perform(delete("/eleicoes/" + eleicao + "/votos").header("Authorization", bearer(eleitor, "ELEITOR")))
                .andExpect(status().is4xxClientError());
        Long candidatoDoVoto = jdbc.queryForObject("select candidato_id from voto where eleicao_id = ?", Long.class, eleicao);
        assertThat(candidatoDoVoto).isEqualTo(presidenteA);
    }

    @Test
    void votoRecusadoDepoisDoEncerramento() throws Exception {
        abrir();
        votar("/votos", eleitor, presidenteA).andExpect(status().isCreated());

        eleicao("ENCERRADA");

        votar("/votos/confirmacao", eleitor, presidenteA).andExpect(status().isConflict());
        votar("/votos", eleitor, presidenteB).andExpect(status().isConflict());
    }

    @Test
    void votoRecusadoAntesDaAbertura() throws Exception {
        votar("/votos", eleitor, presidenteA).andExpect(status().isConflict());
    }

    @Test
    void candidatoNaoExisteNaEleicaoRetorna404() throws Exception {
        abrir();

        votar("/votos", eleitor, 987654321L).andExpect(status().isNotFound());
    }

    @Test
    void corpoSemCandidatoRetorna400() throws Exception {
        abrir();

        mvc.perform(post("/eleicoes/" + eleicao + "/votos").header("Authorization", bearer(eleitor, "ELEITOR"))
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.candidatoId").exists());
    }

    // ---------- CORS ----------

    @Test
    void origensDoIonicPodemChamarAUrnaEOutrasNao() throws Exception {
        for (String origem : List.of("http://localhost:8100", "http://localhost:4200")) {
            mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                            .options("/eleicoes/" + eleicao + "/votos")
                            .header("Origin", origem)
                            .header("Access-Control-Request-Method", "POST")
                            .header("Access-Control-Request-Headers", "content-type,authorization"))
                    .andExpect(status().isOk())
                    .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                            .header().string("Access-Control-Allow-Origin", origem));
        }
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .options("/eleicoes/" + eleicao + "/votos")
                        .header("Origin", "http://evil.example")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isForbidden());
    }

    // ---------- autenticacao e perfis ----------

    @Test
    void semTokenRetorna401() throws Exception {
        mvc.perform(get("/eleicoes/" + eleicao + "/candidatos")).andExpect(status().isUnauthorized());
    }

    @Test
    void tokenInvalidoRetorna401() throws Exception {
        mvc.perform(get("/eleicoes/" + eleicao + "/candidatos").header("Authorization", "Bearer lixo.lixo.lixo"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void usuarioQueNaoEEleitorNaoVota() throws Exception {
        abrir();

        for (String perfil : List.of("CANDIDATO", "CHEFE")) {
            mvc.perform(post("/eleicoes/" + eleicao + "/votos").header("Authorization", bearer(eleitor, perfil))
                    .contentType(MediaType.APPLICATION_JSON).content("{\"candidatoId\":" + presidenteA + "}"))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void eleitorNaoCadastradoNaUrnaNaoVota() throws Exception {
        abrir();

        votar("/votos", 424242L, presidenteA).andExpect(status().isForbidden());
    }

    @Test
    void eleitorRemovidoNaoVotaMais() throws Exception {
        abrir();
        interno(delete("/interno/eleitores/" + eleitor + "?ocorridoEm=" + agora())).andExpect(status().isOk());

        votar("/votos", eleitor, presidenteA).andExpect(status().isForbidden());
    }

    // ---------- API interna ----------

    @Test
    void tokenDeEleitorNaoAbreApiInterna() throws Exception {
        mvc.perform(get("/interno/candidatos/" + presidenteA + "/possui-votos")
                .header("Authorization", bearer(eleitor, "ELEITOR")))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/interno/candidatos/" + presidenteA + "/possui-votos")
                .header("Authorization", bearer(eleitor, "CHEFE")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void apiInternaExigeChaveCorreta() throws Exception {
        mvc.perform(get("/interno/candidatos/" + presidenteA + "/possui-votos")).andExpect(status().isUnauthorized());
        mvc.perform(get("/interno/candidatos/" + presidenteA + "/possui-votos").header("X-Chave-Interna", "errada"))
                .andExpect(status().isUnauthorized());
        interno(get("/interno/candidatos/" + presidenteA + "/possui-votos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.possuiVotos").value(false));
    }

    @Test
    void eventoAtrasadoEIgnorado() throws Exception {
        String t1 = agora();
        String t2 = agora();
        interno(put("/interno/eleicoes/" + eleicao).contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"ABERTA\",\"ocorridoEm\":\"" + t2 + "\"}"))
                .andExpect(jsonPath("$.aplicado").value(true));

        // evento mais antigo chega depois e nao pode fechar a eleicao de volta
        interno(put("/interno/eleicoes/" + eleicao).contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"AGENDADA\",\"ocorridoEm\":\"" + t1 + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.aplicado").value(false));

        mvc.perform(cedula(eleitor)).andExpect(status().isOk());
    }

    @Test
    void eventoRepetidoNaoReaplica() throws Exception {
        String t = agora();
        String corpo = "{\"status\":\"ABERTA\",\"ocorridoEm\":\"" + t + "\"}";
        interno(put("/interno/eleicoes/" + eleicao).contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(jsonPath("$.aplicado").value(true));
        interno(put("/interno/eleicoes/" + eleicao).contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(jsonPath("$.aplicado").value(false));
    }

    @Test
    void candidatoComVotoNaoPodeSerRemovido() throws Exception {
        abrir();
        votar("/votos", eleitor, presidenteA).andExpect(status().isCreated());
        votar("/votos/confirmacao", eleitor, presidenteA).andExpect(status().isCreated());

        interno(get("/interno/candidatos/" + presidenteA + "/possui-votos")).andExpect(jsonPath("$.possuiVotos").value(true));
        interno(delete("/interno/candidatos/" + presidenteA + "?ocorridoEm=" + agora())).andExpect(status().isConflict());

        // sem voto, a remocao e aceita e o candidato sai da cedula
        interno(delete("/interno/candidatos/" + presidenteB + "?ocorridoEm=" + agora())).andExpect(status().isOk());
        mvc.perform(cedula(eleitor)).andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void contagemDevolveVotosPorCandidatoESituacaoDaEleicao() throws Exception {
        abrir();
        votar("/votos", eleitor, presidenteA).andExpect(status().isCreated());
        votar("/votos/confirmacao", eleitor, presidenteA).andExpect(status().isCreated());

        interno(get("/interno/eleicoes/" + eleicao + "/contagem"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ABERTA"))
                .andExpect(jsonPath("$.votos.length()").value(1))
                .andExpect(jsonPath("$.votos[0].candidatoId").value(presidenteA))
                .andExpect(jsonPath("$.votos[0].votos").value(1));

        interno(get("/interno/eleicoes/987654321/contagem")).andExpect(status().isNotFound());
    }

    @Test
    void apiInternaRejeitaEventoInvalido() throws Exception {
        interno(put("/interno/eleicoes/" + eleicao).contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"ABERTA\"}"))
                .andExpect(status().isBadRequest());
        interno(put("/interno/eleicoes/" + eleicao).contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"INEXISTENTE\",\"ocorridoEm\":\"" + agora() + "\"}"))
                .andExpect(status().isBadRequest());
    }

    // ---------- documentacao ----------

    @Test
    void documentacaoPublicaNaoExpoeApiInterna() throws Exception {
        String json = mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(json).contains("/eleicoes/{eleicaoId}/votos/confirmacao");
        assertThat(json).doesNotContain("/interno");
    }

    // ---------- auxiliares ----------

    private void abrir() throws Exception {
        eleicao("ABERTA");
    }

    private void eleicao(String status) throws Exception {
        interno(put("/interno/eleicoes/" + eleicao).contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"" + status + "\",\"ocorridoEm\":\"" + agora() + "\"}"))
                .andExpect(status().isOk());
    }

    private void candidato(long id, String nome, int numero, String cargo, String statusEleicao) throws Exception {
        interno(put("/interno/candidatos/" + id).contentType(MediaType.APPLICATION_JSON).content(String.format(
                "{\"nome\":\"%s\",\"numero\":%d,\"partido\":\"PX\",\"cargo\":\"%s\",\"eleicaoId\":%d,"
                        + "\"eleicaoStatus\":\"%s\",\"ocorridoEm\":\"%s\"}", nome, numero, cargo, eleicao, statusEleicao, agora())))
                .andExpect(status().isOk());
    }

    private ResultActions interno(MockHttpServletRequestBuilder requisicao) throws Exception {
        return mvc.perform(requisicao.header("X-Chave-Interna", chaveInterna));
    }

    private MockHttpServletRequestBuilder cedula(long usuario) {
        return get("/eleicoes/" + eleicao + "/candidatos").header("Authorization", bearer(usuario, "ELEITOR"));
    }

    private ResultActions votar(String caminho, long usuario, long candidatoId) throws Exception {
        return mvc.perform(post("/eleicoes/" + eleicao + caminho).header("Authorization", bearer(usuario, "ELEITOR"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"candidatoId\":" + candidatoId + "}"));
    }

    private String bearer(long usuario, String perfil) {
        return "Bearer " + TokensDeTeste.gerar(segredo, usuario, perfil, TokensDeTeste.daquiAUmaHora());
    }

    private List<String> colunas(String tabela) {
        return jdbc.queryForList("select column_name from information_schema.columns where table_name = ?",
                String.class, tabela);
    }

    /** Instantes estritamente crescentes, como o relogio monotonico do monolito. */
    private static String agora() {
        long micros = RELOGIO.incrementAndGet();
        return Instant.ofEpochSecond(0, 0).plus(micros, ChronoUnit.MICROS).toString();
    }
}
