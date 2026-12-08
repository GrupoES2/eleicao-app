package com.eleicao.votacao;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Sobe o Tomcat de verdade. O MockMvc nao reproduz o despacho de erro do contêiner, que reenvia 403 e 405 para
 * /error; ja houve um bug em que essa rota, bloqueada, transformava 403 em 401 so fora dos testes.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class PerfilComServidorRealTest {

    @Autowired TestRestTemplate http;
    @Value("${token.segredo}") String segredo;

    private ResponseEntity<String> get(String caminho, String perfil) {
        HttpHeaders cabecalhos = new HttpHeaders();
        if (perfil != null) {
            cabecalhos.setBearerAuth(TokensDeTeste.gerar(segredo, 1, perfil, TokensDeTeste.daquiAUmaHora()));
        }
        return http.exchange(caminho, HttpMethod.GET, new HttpEntity<>(cabecalhos), String.class);
    }

    @Test
    void perfilSemPermissaoRecebe403EAusenciaDeTokenRecebe401() {
        assertThat(get("/eleicoes/1/participacao", "CHEFE").getStatusCode().value()).isEqualTo(403);
        assertThat(get("/eleicoes/1/participacao", "CANDIDATO").getStatusCode().value()).isEqualTo(403);
        assertThat(get("/eleicoes/1/participacao", null).getStatusCode().value()).isEqualTo(401);
    }

    @Test
    void metodoNaoPermitidoRetorna405EnaoUmErroDeAutenticacao() {
        HttpHeaders cabecalhos = new HttpHeaders();
        cabecalhos.setBearerAuth(TokensDeTeste.gerar(segredo, 1, "ELEITOR", TokensDeTeste.daquiAUmaHora()));

        ResponseEntity<String> resposta = http.exchange("/eleicoes/1/votos", HttpMethod.GET, new HttpEntity<>(cabecalhos), String.class);

        assertThat(resposta.getStatusCode().value()).isEqualTo(405);
    }
}
