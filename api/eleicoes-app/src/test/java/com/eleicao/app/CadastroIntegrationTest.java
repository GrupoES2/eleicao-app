package com.eleicao.app;

import com.eleicao.app.integracao.EventoUrna;
import com.eleicao.app.integracao.EventoUrnaRepository;
import com.eleicao.app.integracao.TipoEvento;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static com.eleicao.app.ApiTestSupport.bearer;
import static com.eleicao.app.ApiTestSupport.json;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Teste de integracao do cadastro: login, perfis, eleitores, candidatos e ciclo da eleicao, com banco real
 * (H2 em memoria) e a urna apontada para um endereco fechado, como no perfil de teste.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CadastroIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired JdbcTemplate jdbc;
    @Autowired EventoUrnaRepository eventos;

    ApiTestSupport api;
    String chefe;

    @BeforeEach
    void preparar() throws Exception {
        api = new ApiTestSupport(mvc, mapper);
        chefe = api.tokenChefe();
    }

    // ---------- autenticacao ----------

    @Test
    void loginDevolveTokenEPerfil() throws Exception {
        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json("login", "chefe", "senha", "chefe123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.tipo").value("Bearer"))
                .andExpect(jsonPath("$.usuario.perfil").value("CHEFE"))
                .andExpect(jsonPath("$.expiraEm").isNotEmpty());
    }

    @Test
    void loginComSenhaErradaOuLoginInexistenteDaAMesmaResposta() throws Exception {
        String senhaErrada = mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json("login", "chefe", "senha", "errada")))
                .andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString();
        String loginInexistente = mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json("login", "ninguem", "senha", "errada")))
                .andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString();

        assertThat(mapper.readTree(senhaErrada).get("mensagem")).isEqualTo(mapper.readTree(loginInexistente).get("mensagem"));
    }

    @Test
    void loginSemCamposRetorna400() throws Exception {
        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.login").exists())
                .andExpect(jsonPath("$.campos.senha").exists());
    }

    @Test
    void senhaFicaArmazenadaComHash() throws Exception {
        long n = ApiTestSupport.proximo();
        api.criarEleitor(chefe, n);

        String armazenada = jdbc.queryForObject("select senha_hash from usuario where login = ?", String.class, "eleitor-" + n);

        assertThat(armazenada).startsWith("$2").doesNotContain("senha-" + n);
    }

    // ---------- CORS ----------

    @Test
    void origensDoIonicPodemChamarAApiEOutrasNao() throws Exception {
        for (String origem : List.of("http://localhost:8100", "http://localhost:4200")) {
            mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options("/auth/login")
                            .header("Origin", origem)
                            .header("Access-Control-Request-Method", "POST")
                            .header("Access-Control-Request-Headers", "content-type,authorization"))
                    .andExpect(status().isOk())
                    .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                            .header().string("Access-Control-Allow-Origin", origem));
        }
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options("/auth/login")
                        .header("Origin", "http://evil.example")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isForbidden());
    }

    // ---------- perfis ----------

    @Test
    void endpointsDoChefeExigemTokenEPerfilChefe() throws Exception {
        long n = ApiTestSupport.proximo();
        api.criarEleitor(chefe, n);
        String eleitor = api.token("eleitor-" + n, "senha-" + n);

        mvc.perform(get("/eleitores")).andExpect(status().isUnauthorized());
        mvc.perform(get("/eleitores").header("Authorization", "Bearer lixo.lixo.lixo")).andExpect(status().isUnauthorized());
        mvc.perform(get("/eleitores").header("Authorization", bearer(eleitor))).andExpect(status().isForbidden());
        mvc.perform(get("/candidatos").header("Authorization", bearer(eleitor))).andExpect(status().isForbidden());
        mvc.perform(post("/eleicoes").header("Authorization", bearer(eleitor)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"data\":\"2030-10-06\",\"turno\":1,\"horarioAbertura\":\"08:00\",\"horarioEncerramento\":\"17:00\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void chefeTambemPodeUsarHttpBasic() throws Exception {
        mvc.perform(get("/eleitores").with(httpBasic("chefe", "chefe123"))).andExpect(status().isOk());
        mvc.perform(get("/eleitores").with(httpBasic("chefe", "errada"))).andExpect(status().isUnauthorized());
    }

    @Test
    void eleitorEcandidatoConsultamEleicoesMasNaoAlteram() throws Exception {
        long n = ApiTestSupport.proximo();
        long eleicao = api.criarEleicao(chefe);
        api.criarEleitor(chefe, n);
        String eleitor = api.token("eleitor-" + n, "senha-" + n);

        mvc.perform(get("/eleicoes/" + eleicao).header("Authorization", bearer(eleitor)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("AGENDADA"));
        mvc.perform(post("/eleicoes/" + eleicao + "/abertura").header("Authorization", bearer(eleitor)))
                .andExpect(status().isForbidden());
        mvc.perform(post("/eleicoes/" + eleicao + "/encerramento").header("Authorization", bearer(eleitor)))
                .andExpect(status().isForbidden());
    }

    @Test
    void eleitorRecemCadastradoFazLoginEExcluidoNaoFazMais() throws Exception {
        long n = ApiTestSupport.proximo();
        long id = api.criarEleitor(chefe, n);
        api.token("eleitor-" + n, "senha-" + n);

        mvc.perform(delete("/eleitores/" + id).header("Authorization", bearer(chefe))).andExpect(status().isNoContent());

        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json("login", "eleitor-" + n, "senha", "senha-" + n)))
                .andExpect(status().isUnauthorized());
    }

    // ---------- eleitores ----------

    @Test
    void chefeFazCrudDeEleitores() throws Exception {
        long n = ApiTestSupport.proximo();
        long id = api.criarEleitor(chefe, n);

        mvc.perform(get("/eleitores/" + id).header("Authorization", bearer(chefe)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.login").value("eleitor-" + n))
                .andExpect(jsonPath("$.senha").doesNotExist())
                .andExpect(jsonPath("$.senhaHash").doesNotExist());
        assertThat(api.consultar("/eleitores", chefe).findValuesAsText("id")).contains(String.valueOf(id));

        mvc.perform(put("/eleitores/" + id).header("Authorization", bearer(chefe)).contentType(MediaType.APPLICATION_JSON)
                        .content(json("nome", "Novo Nome", "login", "eleitor-" + n, "senha", "", "tituloEleitor", String.format("%012d", n))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Novo Nome"));
        // senha vazia manteve a antiga
        api.token("eleitor-" + n, "senha-" + n);

        mvc.perform(delete("/eleitores/" + id).header("Authorization", bearer(chefe))).andExpect(status().isNoContent());
        mvc.perform(get("/eleitores/" + id).header("Authorization", bearer(chefe))).andExpect(status().isNotFound());
    }

    @Test
    void cadastroDeEleitorValidaCamposEDuplicidade() throws Exception {
        long n = ApiTestSupport.proximo();
        api.criarEleitor(chefe, n);

        // login repetido
        mvc.perform(post("/eleitores").header("Authorization", bearer(chefe)).contentType(MediaType.APPLICATION_JSON)
                        .content(json("nome", "X", "login", "eleitor-" + n, "senha", "abc", "tituloEleitor", "999999999999")))
                .andExpect(status().isConflict());
        // titulo repetido
        mvc.perform(post("/eleitores").header("Authorization", bearer(chefe)).contentType(MediaType.APPLICATION_JSON)
                        .content(json("nome", "X", "login", "outro-" + n, "senha", "abc", "tituloEleitor", String.format("%012d", n))))
                .andExpect(status().isConflict());
        // titulo curto e senha ausente
        mvc.perform(post("/eleitores").header("Authorization", bearer(chefe)).contentType(MediaType.APPLICATION_JSON)
                        .content(json("nome", "X", "login", "novo-" + n, "tituloEleitor", "123")))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/eleitores").header("Authorization", bearer(chefe)).contentType(MediaType.APPLICATION_JSON)
                        .content(json("nome", "X", "login", "novo-" + n, "tituloEleitor", "888888888888")))
                .andExpect(status().isBadRequest());
    }

    // ---------- eleicoes ----------

    @Test
    void eleicaoPercorreAgendadaAbertaEncerrada() throws Exception {
        long eleicao = api.criarEleicao(chefe);

        mvc.perform(get("/eleicoes/" + eleicao).header("Authorization", bearer(chefe)))
                .andExpect(jsonPath("$.status").value("AGENDADA"))
                .andExpect(jsonPath("$.turno").value(1))
                .andExpect(jsonPath("$.horarioAbertura").value("08:00:00"));

        mvc.perform(post("/eleicoes/" + eleicao + "/encerramento").header("Authorization", bearer(chefe)))
                .andExpect(status().isConflict());
        mvc.perform(post("/eleicoes/" + eleicao + "/abertura").header("Authorization", bearer(chefe)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ABERTA"));
        mvc.perform(post("/eleicoes/" + eleicao + "/abertura").header("Authorization", bearer(chefe)))
                .andExpect(status().isConflict());
        mvc.perform(post("/eleicoes/" + eleicao + "/encerramento").header("Authorization", bearer(chefe)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ENCERRADA"));
        mvc.perform(post("/eleicoes/" + eleicao + "/abertura").header("Authorization", bearer(chefe)))
                .andExpect(status().isConflict());
        mvc.perform(post("/eleicoes/" + eleicao + "/encerramento").header("Authorization", bearer(chefe)))
                .andExpect(status().isConflict());
    }

    @Test
    void eleicaoSoPodeSerAlteradaEnquantoAgendada() throws Exception {
        long eleicao = api.criarEleicao(chefe);
        String novo = "{\"data\":\"2030-11-03\",\"turno\":2,\"horarioAbertura\":\"09:00\",\"horarioEncerramento\":\"18:00\"}";

        mvc.perform(put("/eleicoes/" + eleicao).header("Authorization", bearer(chefe)).contentType(MediaType.APPLICATION_JSON).content(novo))
                .andExpect(status().isOk()).andExpect(jsonPath("$.turno").value(2));

        api.abrir(chefe, eleicao);
        mvc.perform(put("/eleicoes/" + eleicao).header("Authorization", bearer(chefe)).contentType(MediaType.APPLICATION_JSON).content(novo))
                .andExpect(status().isConflict());
    }

    @Test
    void cadastroDeEleicaoValidaTurnoEHorarios() throws Exception {
        mvc.perform(post("/eleicoes").header("Authorization", bearer(chefe)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"data\":\"2030-10-06\",\"turno\":3,\"horarioAbertura\":\"08:00\",\"horarioEncerramento\":\"17:00\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.campos.turno").exists());
        mvc.perform(post("/eleicoes").header("Authorization", bearer(chefe)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"data\":\"2030-10-06\",\"turno\":1,\"horarioAbertura\":\"17:00\",\"horarioEncerramento\":\"08:00\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/eleicoes").header("Authorization", bearer(chefe)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"turno\":1}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void eleicaoInexistenteRetorna404() throws Exception {
        mvc.perform(get("/eleicoes/987654321").header("Authorization", bearer(chefe))).andExpect(status().isNotFound());
        mvc.perform(post("/eleicoes/987654321/abertura").header("Authorization", bearer(chefe))).andExpect(status().isNotFound());
    }

    // ---------- candidatos ----------

    @Test
    void chefeFazCrudDeCandidatosAssociadosACargoEEleicao() throws Exception {
        long n = ApiTestSupport.proximo();
        long eleicao = api.criarEleicao(chefe);
        long id = api.criarCandidato(chefe, n, eleicao, "GOVERNADOR", 45);

        mvc.perform(get("/candidatos/" + id).header("Authorization", bearer(chefe)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cargo").value("GOVERNADOR"))
                .andExpect(jsonPath("$.eleicaoId").value(eleicao))
                .andExpect(jsonPath("$.numero").value(45));
        mvc.perform(get("/candidatos?eleicaoId=" + eleicao + "&cargo=GOVERNADOR").header("Authorization", bearer(chefe)))
                .andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get("/candidatos?eleicaoId=" + eleicao + "&cargo=SENADOR").header("Authorization", bearer(chefe)))
                .andExpect(jsonPath("$.length()").value(0));

        String alterado = "{\"nome\":\"Nome Novo\",\"login\":\"cand-" + n + "\",\"numero\":46,\"partido\":\"PZ\","
                + "\"cargo\":\"GOVERNADOR\",\"eleicaoId\":" + eleicao + "}";
        mvc.perform(put("/candidatos/" + id).header("Authorization", bearer(chefe)).contentType(MediaType.APPLICATION_JSON).content(alterado))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Nome Novo"))
                .andExpect(jsonPath("$.numero").value(46))
                .andExpect(jsonPath("$.partido").value("PZ"));
        // o candidato tambem tem login
        api.token("cand-" + n, "senha-" + n);
    }

    @Test
    void numeroDeCandidatoEUnicoPorCargoEEleicao() throws Exception {
        long n = ApiTestSupport.proximo();
        long eleicao = api.criarEleicao(chefe);
        api.criarCandidato(chefe, n, eleicao, "PRESIDENTE", 13);

        String repetido = "{\"nome\":\"Outro\",\"login\":\"cand-r-" + n + "\",\"senha\":\"abc\",\"numero\":13,\"partido\":\"PX\","
                + "\"cargo\":\"PRESIDENTE\",\"eleicaoId\":" + eleicao + "}";
        mvc.perform(post("/candidatos").header("Authorization", bearer(chefe)).contentType(MediaType.APPLICATION_JSON).content(repetido))
                .andExpect(status().isConflict());

        // o mesmo numero em outro cargo e permitido
        api.criarCandidato(chefe, n + 1_000_000, eleicao, "GOVERNADOR", 13);
    }

    @Test
    void candidatoExigeEleicaoExistenteEAgendada() throws Exception {
        long n = ApiTestSupport.proximo();
        String semEleicao = "{\"nome\":\"X\",\"login\":\"cand-s-" + n + "\",\"senha\":\"abc\",\"numero\":1,\"partido\":\"PX\","
                + "\"cargo\":\"SENADOR\",\"eleicaoId\":987654321}";
        mvc.perform(post("/candidatos").header("Authorization", bearer(chefe)).contentType(MediaType.APPLICATION_JSON).content(semEleicao))
                .andExpect(status().isNotFound());

        long eleicao = api.criarEleicao(chefe);
        api.abrir(chefe, eleicao);
        String naAberta = "{\"nome\":\"X\",\"login\":\"cand-a-" + n + "\",\"senha\":\"abc\",\"numero\":1,\"partido\":\"PX\","
                + "\"cargo\":\"SENADOR\",\"eleicaoId\":" + eleicao + "}";
        mvc.perform(post("/candidatos").header("Authorization", bearer(chefe)).contentType(MediaType.APPLICATION_JSON).content(naAberta))
                .andExpect(status().isConflict());
    }

    @Test
    void cadastroDeCandidatoValidaCampos() throws Exception {
        mvc.perform(post("/candidatos").header("Authorization", bearer(chefe)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"X\",\"login\":\"abc\",\"senha\":\"abc\",\"numero\":0,\"partido\":\"PX\",\"cargo\":\"PRESIDENTE\",\"eleicaoId\":1}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.campos.numero").exists());
        mvc.perform(post("/candidatos").header("Authorization", bearer(chefe)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"X\",\"login\":\"abc\",\"senha\":\"abc\",\"numero\":5,\"partido\":\"PX\",\"cargo\":\"PREFEITO\",\"eleicaoId\":1}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void depoisDaAberturaSoNomeEPartidoDoCandidatoMudam() throws Exception {
        long n = ApiTestSupport.proximo();
        long eleicao = api.criarEleicao(chefe);
        long id = api.criarCandidato(chefe, n, eleicao, "SENADOR", 123);
        api.abrir(chefe, eleicao);

        String mudaNumero = "{\"nome\":\"Candidato\",\"login\":\"cand-" + n + "\",\"numero\":124,\"partido\":\"PX\","
                + "\"cargo\":\"SENADOR\",\"eleicaoId\":" + eleicao + "}";
        String mudaPartido = "{\"nome\":\"Candidato\",\"login\":\"cand-" + n + "\",\"numero\":123,\"partido\":\"PNOVO\","
                + "\"cargo\":\"SENADOR\",\"eleicaoId\":" + eleicao + "}";
        mvc.perform(put("/candidatos/" + id).header("Authorization", bearer(chefe)).contentType(MediaType.APPLICATION_JSON).content(mudaNumero))
                .andExpect(status().isConflict());
        mvc.perform(put("/candidatos/" + id).header("Authorization", bearer(chefe)).contentType(MediaType.APPLICATION_JSON).content(mudaPartido))
                .andExpect(status().isOk()).andExpect(jsonPath("$.partido").value("PNOVO"));
    }

    @Test
    void exclusaoDeCandidatoSemAUrnaNoArERecusadaECandidatoPermanece() throws Exception {
        long n = ApiTestSupport.proximo();
        long eleicao = api.criarEleicao(chefe);
        long id = api.criarCandidato(chefe, n, eleicao, "PRESIDENTE", 77);

        // no perfil de teste a urna aponta para um endereco fechado
        mvc.perform(delete("/candidatos/" + id).header("Authorization", bearer(chefe)))
                .andExpect(status().isServiceUnavailable());

        mvc.perform(get("/candidatos/" + id).header("Authorization", bearer(chefe))).andExpect(status().isOk());
        assertThat(eventosDe(TipoEvento.CANDIDATO_REMOVIDO, id)).isEmpty();
    }

    // ---------- eventos para a urna ----------

    @Test
    void cadastroEFatosDeEleicaoViramEventosNaOrdemEmQueOcorreram() throws Exception {
        long n = ApiTestSupport.proximo();
        long eleicao = api.criarEleicao(chefe);
        long candidato = api.criarCandidato(chefe, n, eleicao, "PRESIDENTE", 55);
        long eleitor = api.criarEleitor(chefe, n);
        api.abrir(chefe, eleicao);
        api.encerrar(chefe, eleicao);

        List<EventoUrna> daEleicao = eventosDe(TipoEvento.ELEICAO_ATUALIZADA, eleicao);
        assertThat(daEleicao).hasSize(3);
        assertThat(daEleicao).extracting(EventoUrna::getPayload)
                .satisfiesExactly(
                        p -> assertThat(p).contains("AGENDADA"),
                        p -> assertThat(p).contains("\"ABERTA\""),
                        p -> assertThat(p).contains("ENCERRADA"));
        // ocorridoEm estritamente crescente: a urna descarta evento que nao seja posterior
        assertThat(daEleicao.get(1).getOcorridoEm()).isAfter(daEleicao.get(0).getOcorridoEm());
        assertThat(daEleicao.get(2).getOcorridoEm()).isAfter(daEleicao.get(1).getOcorridoEm());

        List<EventoUrna> doCandidato = eventosDe(TipoEvento.CANDIDATO_ATUALIZADO, candidato);
        assertThat(doCandidato).hasSize(1);
        assertThat(doCandidato.get(0).getPayload())
                .contains("\"numero\":55").contains("\"cargo\":\"PRESIDENTE\"")
                .contains("\"eleicaoId\":" + eleicao).contains("\"eleicaoStatus\":\"AGENDADA\"");
        assertThat(doCandidato.get(0).isPublicado()).isFalse(); // publicador desligado no perfil de teste

        assertThat(eventosDe(TipoEvento.ELEITOR_ATUALIZADO, eleitor)).hasSize(1);
    }

    @Test
    void excluirEleitorEnfileiraRemocao() throws Exception {
        long n = ApiTestSupport.proximo();
        long id = api.criarEleitor(chefe, n);

        mvc.perform(delete("/eleitores/" + id).header("Authorization", bearer(chefe))).andExpect(status().isNoContent());

        assertThat(eventosDe(TipoEvento.ELEITOR_REMOVIDO, id)).hasSize(1);
    }

    @Test
    void sincronizacaoReenfileiraEleicaoCandidatosEEleitores() throws Exception {
        long n = ApiTestSupport.proximo();
        long eleicao = api.criarEleicao(chefe);
        long candidato = api.criarCandidato(chefe, n, eleicao, "SENADOR", 321);
        long eleitor = api.criarEleitor(chefe, n);

        mvc.perform(post("/eleicoes/" + eleicao + "/sincronizacao").header("Authorization", bearer(chefe)))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.eventosEnfileirados").isNumber());

        assertThat(eventosDe(TipoEvento.ELEICAO_ATUALIZADA, eleicao)).hasSize(2);
        assertThat(eventosDe(TipoEvento.CANDIDATO_ATUALIZADO, candidato)).hasSize(2);
        assertThat(eventosDe(TipoEvento.ELEITOR_ATUALIZADO, eleitor)).hasSize(2);
    }

    // ---------- documentacao ----------

    @Test
    void swaggerEstaPublicadoESemExigirLogin() throws Exception {
        String json = mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(json).contains("/auth/login", "/eleicoes/{id}/abertura", "/eleitores", "/candidatos",
                "/eleicoes/{eleicaoId}/apuracao", "/eleicoes/{eleicaoId}/resultado");
        mvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
    }

    private List<EventoUrna> eventosDe(TipoEvento tipo, long entidadeId) {
        return eventos.findAll().stream()
                .filter(e -> e.getTipo() == tipo && e.getEntidadeId() == entidadeId)
                .sorted((a, b) -> Long.compare(a.getId(), b.getId()))
                .toList();
    }
}
