package com.eleicao.app;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.concurrent.atomic.AtomicLong;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Atalhos de HTTP para os testes de integracao. Cada chamada gera logins e titulos unicos. */
public class ApiTestSupport {

    public static final String LOGIN_CHEFE = "chefe";
    public static final String SENHA_CHEFE = "chefe123";

    private static final AtomicLong SEQ = new AtomicLong(1);

    private final MockMvc mvc;
    private final ObjectMapper mapper;

    public ApiTestSupport(MockMvc mvc, ObjectMapper mapper) {
        this.mvc = mvc;
        this.mapper = mapper;
    }

    public static long proximo() {
        return SEQ.getAndIncrement();
    }

    public String token(String login, String senha) throws Exception {
        String corpo = mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json("login", login, "senha", senha)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return mapper.readTree(corpo).get("token").asText();
    }

    public String tokenChefe() throws Exception {
        return token(LOGIN_CHEFE, SENHA_CHEFE);
    }

    public static String bearer(String token) {
        return "Bearer " + token;
    }

    public long criarEleicao(String tokenChefe) throws Exception {
        return id(mvc.perform(post("/eleicoes").header("Authorization", bearer(tokenChefe))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"data\":\"2030-10-06\",\"turno\":1,\"horarioAbertura\":\"08:00\",\"horarioEncerramento\":\"17:00\"}")));
    }

    /** Cadastra um eleitor e devolve o id. O login e a senha tem o formato eleitor-N / senha-N. */
    public long criarEleitor(String tokenChefe, long n) throws Exception {
        return id(mvc.perform(post("/eleitores").header("Authorization", bearer(tokenChefe))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json("nome", "Eleitor " + n, "login", "eleitor-" + n, "senha", "senha-" + n,
                        "tituloEleitor", String.format("%012d", n)))));
    }

    /** Cadastra um candidato (login cand-N, senha senha-N) e devolve o id. */
    public long criarCandidato(String tokenChefe, long n, long eleicaoId, String cargo, int numero) throws Exception {
        String corpo = "{\"nome\":\"Candidato " + n + "\",\"login\":\"cand-" + n + "\",\"senha\":\"senha-" + n
                + "\",\"numero\":" + numero + ",\"partido\":\"PX\",\"cargo\":\"" + cargo + "\",\"eleicaoId\":" + eleicaoId + "}";
        return id(mvc.perform(post("/candidatos").header("Authorization", bearer(tokenChefe))
                .contentType(MediaType.APPLICATION_JSON).content(corpo)));
    }

    public void abrir(String tokenChefe, long eleicaoId) throws Exception {
        mvc.perform(post("/eleicoes/" + eleicaoId + "/abertura").header("Authorization", bearer(tokenChefe)))
                .andExpect(status().isOk());
    }

    public void encerrar(String tokenChefe, long eleicaoId) throws Exception {
        mvc.perform(post("/eleicoes/" + eleicaoId + "/encerramento").header("Authorization", bearer(tokenChefe)))
                .andExpect(status().isOk());
    }

    public JsonNode corpo(ResultActions resultado) throws Exception {
        return mapper.readTree(resultado.andReturn().getResponse().getContentAsString());
    }

    public JsonNode consultar(String caminho, String token) throws Exception {
        return corpo(mvc.perform(get(caminho).header("Authorization", bearer(token))).andExpect(status().isOk()));
    }

    private long id(ResultActions resultado) throws Exception {
        return corpo(resultado.andExpect(status().isCreated())).get("id").asLong();
    }

    public static String json(String... paresChaveValor) {
        StringBuilder sb = new StringBuilder("{");
        for (int i = 0; i < paresChaveValor.length; i += 2) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append('"').append(paresChaveValor[i]).append("\":\"").append(paresChaveValor[i + 1]).append('"');
        }
        return sb.append('}').toString();
    }
}
