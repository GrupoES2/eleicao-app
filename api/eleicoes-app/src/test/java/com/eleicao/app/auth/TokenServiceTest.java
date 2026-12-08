package com.eleicao.app.auth;

import com.eleicao.app.usuario.Perfil;
import com.eleicao.app.usuario.Usuario;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;

/** Teste unitario: emissao e validacao do token HS256, sem Spring. */
class TokenServiceTest {

    private static final String SEGREDO = "segredo-de-teste-com-mais-de-32-caracteres-ok";
    private static final Instant AGORA = Instant.parse("2030-01-01T12:00:00Z");

    private final ObjectMapper mapper = new ObjectMapper();

    private TokenService servico(String segredo, Instant agora) {
        return new TokenService(new TokenProperties(segredo, 2), mapper, Clock.fixed(agora, ZoneOffset.UTC));
    }

    private Usuario usuario(long id, Perfil perfil) {
        Usuario u = new Usuario("Fulano", "fulano", "hash", perfil);
        ReflectionTestUtils.setField(u, "id", id);
        return u;
    }

    @Test
    void emiteTokenComIdPerfilEValidadeDeDuasHoras() throws Exception {
        TokenService servico = servico(SEGREDO, AGORA);

        TokenService.TokenEmitido token = servico.emitir(usuario(42, Perfil.ELEITOR));

        assertThat(token.expiraEm()).isEqualTo(AGORA.plusSeconds(2 * 3600));
        JsonNode corpo = mapper.readTree(Base64.getUrlDecoder().decode(token.valor().split("\\.")[1]));
        assertThat(corpo.get("sub").asText()).isEqualTo("42");
        assertThat(corpo.get("cargo").asText()).isEqualTo("ELEITOR");
        assertThat(corpo.get("exp").asLong()).isEqualTo(AGORA.plusSeconds(7200).getEpochSecond());
    }

    @Test
    void tokenEmitidoEValidado() {
        TokenService servico = servico(SEGREDO, AGORA);
        String token = servico.emitir(usuario(7, Perfil.CANDIDATO)).valor();

        UsuarioLogado logado = servico.validar(token).orElseThrow();

        assertThat(logado.id()).isEqualTo(7L);
        assertThat(logado.perfil()).isEqualTo(Perfil.CANDIDATO);
    }

    @Test
    void tokenExpiraDepoisDeDuasHoras() {
        String token = servico(SEGREDO, AGORA).emitir(usuario(7, Perfil.ELEITOR)).valor();

        assertThat(servico(SEGREDO, AGORA.plusSeconds(7199)).validar(token)).isPresent();
        assertThat(servico(SEGREDO, AGORA.plusSeconds(7200)).validar(token)).isEmpty();
    }

    @Test
    void recusaSegredoDiferente() {
        String token = servico(SEGREDO, AGORA).emitir(usuario(7, Perfil.CHEFE)).valor();

        assertThat(servico("outro-segredo-completamente-diferente-123", AGORA).validar(token)).isEmpty();
    }

    @Test
    void recusaCorpoAdulterado() {
        TokenService servico = servico(SEGREDO, AGORA);
        String[] eleitor = servico.emitir(usuario(7, Perfil.ELEITOR)).valor().split("\\.");
        String[] chefe = servico.emitir(usuario(7, Perfil.CHEFE)).valor().split("\\.");

        // corpo de CHEFE com a assinatura do token de ELEITOR
        assertThat(servico.validar(chefe[0] + "." + chefe[1] + "." + eleitor[2])).isEmpty();
    }

    @Test
    void recusaLixo() {
        TokenService servico = servico(SEGREDO, AGORA);

        assertThat(servico.validar(null)).isEmpty();
        assertThat(servico.validar("")).isEmpty();
        assertThat(servico.validar("a.b.c")).isEmpty();
        assertThat(servico.validar("###.###.###")).isEmpty();
    }
}
