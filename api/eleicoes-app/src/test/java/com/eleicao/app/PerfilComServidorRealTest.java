package com.eleicao.app;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Sobe o Tomcat de verdade. O MockMvc nao reproduz o despacho de erro do contêiner, que reenvia 403 e 405 para
 * /error; ja houve um bug em que essa rota, bloqueada, transformava 403 em 401 so fora dos testes.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class PerfilComServidorRealTest {

    @Autowired TestRestTemplate http;
    @Autowired ObjectMapper mapper;

    private String login(String login, String senha) throws Exception {
        HttpHeaders json = new HttpHeaders();
        json.setContentType(MediaType.APPLICATION_JSON);
        ResponseEntity<String> r = http.postForEntity("/auth/login",
                new HttpEntity<>(ApiTestSupport.json("login", login, "senha", senha), json), String.class);
        assertThat(r.getStatusCode().value()).isEqualTo(200);
        return mapper.readTree(r.getBody()).get("token").asText();
    }

    private int get(String caminho, String token) {
        HttpHeaders cabecalhos = new HttpHeaders();
        if (token != null) {
            cabecalhos.setBearerAuth(token);
        }
        return http.exchange(caminho, HttpMethod.GET, new HttpEntity<>(cabecalhos), String.class).getStatusCode().value();
    }

    @Test
    void eleitorNosEndpointsDoChefeRecebe403EAnonimoRecebe401() throws Exception {
        long n = 3_000_000 + ApiTestSupport.proximo();
        String chefe = login("chefe", "chefe123");
        HttpHeaders cabecalhos = new HttpHeaders();
        cabecalhos.setContentType(MediaType.APPLICATION_JSON);
        cabecalhos.setBearerAuth(chefe);
        ResponseEntity<String> criado = http.postForEntity("/eleitores", new HttpEntity<>(ApiTestSupport.json(
                "nome", "Real " + n, "login", "real-" + n, "senha", "senha-" + n,
                "tituloEleitor", String.format("%012d", n)), cabecalhos), String.class);
        assertThat(criado.getStatusCode().value()).isEqualTo(201);
        String eleitor = login("real-" + n, "senha-" + n);

        assertThat(get("/eleitores", eleitor)).isEqualTo(403);
        assertThat(get("/candidatos", eleitor)).isEqualTo(403);
        assertThat(get("/eleitores", null)).isEqualTo(401);
        assertThat(get("/eleitores", chefe)).isEqualTo(200);
    }
}
