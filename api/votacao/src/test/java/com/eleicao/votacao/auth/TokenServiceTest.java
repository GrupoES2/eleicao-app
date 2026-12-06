package com.eleicao.votacao.auth;

import com.eleicao.votacao.TokensDeTeste;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/** Teste unitario: a urna valida o token sozinha, sem subir Spring nem chamar o monolito. */
class TokenServiceTest {

    private static final String SEGREDO = "segredo-de-teste-com-mais-de-32-caracteres-ok";
    private static final Instant AGORA = Instant.parse("2030-01-01T12:00:00Z");

    private final TokenService servico = new TokenService(new TokenProperties(SEGREDO), new ObjectMapper(),
            Clock.fixed(AGORA, ZoneOffset.UTC));

    @Test
    void aceitaTokenValidoEExtraiIdEPerfil() {
        String token = TokensDeTeste.gerar(SEGREDO, 42, "ELEITOR", AGORA.getEpochSecond() + 60);

        Optional<UsuarioAutenticado> usuario = servico.validar(token);

        assertThat(usuario).contains(new UsuarioAutenticado(42, "ELEITOR"));
    }

    @Test
    void recusaTokenExpirado() {
        String token = TokensDeTeste.gerar(SEGREDO, 42, "ELEITOR", AGORA.getEpochSecond());

        assertThat(servico.validar(token)).isEmpty();
    }

    @Test
    void recusaTokenAssinadoComOutroSegredo() {
        String token = TokensDeTeste.gerar("outro-segredo-completamente-diferente-123", 42, "ELEITOR",
                AGORA.getEpochSecond() + 60);

        assertThat(servico.validar(token)).isEmpty();
    }

    @Test
    void recusaTokenComCorpoAdulterado() {
        String original = TokensDeTeste.gerar(SEGREDO, 42, "ELEITOR", AGORA.getEpochSecond() + 60);
        String outro = TokensDeTeste.gerar(SEGREDO, 42, "CHEFE", AGORA.getEpochSecond() + 60);
        // cabecalho e corpo do token "CHEFE" com a assinatura do token "ELEITOR"
        String[] a = original.split("\\.");
        String[] b = outro.split("\\.");
        String adulterado = b[0] + "." + b[1] + "." + a[2];

        assertThat(servico.validar(adulterado)).isEmpty();
    }

    @Test
    void recusaAlgoritmoDiferenteDeHs256MesmoComAssinaturaCorreta() {
        String token = TokensDeTeste.gerarComAlgoritmo(SEGREDO, "none", 42, "ELEITOR", AGORA.getEpochSecond() + 60);

        assertThat(servico.validar(token)).isEmpty();
    }

    @Test
    void recusaLixo() {
        assertThat(servico.validar(null)).isEmpty();
        assertThat(servico.validar("")).isEmpty();
        assertThat(servico.validar("a.b")).isEmpty();
        assertThat(servico.validar("a.b.c")).isEmpty();
        assertThat(servico.validar("###.###.###")).isEmpty();
    }
}
