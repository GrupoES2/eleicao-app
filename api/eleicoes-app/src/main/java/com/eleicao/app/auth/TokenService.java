package com.eleicao.app.auth;

import com.eleicao.app.usuario.Perfil;
import com.eleicao.app.usuario.Usuario;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;

/**
 * Emite e valida tokens HS256. Claims: {@code sub} = id do usuario, {@code cargo} = perfil do usuario
 * (CHEFE, ELEITOR ou CANDIDATO; nao e o cargo eletivo), {@code iat} e {@code exp} em segundos.
 * A urna valida a assinatura com o mesmo segredo, sem chamar este servico.
 */
@Service
public class TokenService {

    private static final String ALGORITMO = "HmacSHA256";
    private static final Base64.Encoder CODIFICADOR = Base64.getUrlEncoder().withoutPadding();

    private final byte[] segredo;
    private final Duration validade;
    private final ObjectMapper mapper;
    private final Clock relogio;

    public TokenService(TokenProperties propriedades, ObjectMapper mapper, Clock relogio) {
        this.segredo = propriedades.segredo().getBytes(StandardCharsets.UTF_8);
        this.validade = Duration.ofHours(propriedades.validadeHoras());
        this.mapper = mapper;
        this.relogio = relogio;
    }

    public TokenEmitido emitir(Usuario usuario) {
        Instant agora = relogio.instant();
        Instant expiraEm = agora.plus(validade);
        try {
            ObjectNode cabecalho = mapper.createObjectNode().put("alg", "HS256").put("typ", "JWT");
            ObjectNode corpo = mapper.createObjectNode()
                    .put("sub", String.valueOf(usuario.getId()))
                    .put("cargo", usuario.getPerfil().name())
                    .put("iat", agora.getEpochSecond())
                    .put("exp", expiraEm.getEpochSecond());
            String conteudo = CODIFICADOR.encodeToString(mapper.writeValueAsBytes(cabecalho))
                    + "." + CODIFICADOR.encodeToString(mapper.writeValueAsBytes(corpo));
            String assinatura = CODIFICADOR.encodeToString(assinar(conteudo));
            return new TokenEmitido(conteudo + "." + assinatura, expiraEm);
        } catch (Exception e) {
            throw new IllegalStateException("Falha ao emitir token", e);
        }
    }

    public Optional<UsuarioLogado> validar(String token) {
        if (token == null) {
            return Optional.empty();
        }
        String[] partes = token.split("\\.", -1);
        if (partes.length != 3) {
            return Optional.empty();
        }
        try {
            byte[] esperado = assinar(partes[0] + "." + partes[1]);
            byte[] recebido = Base64.getUrlDecoder().decode(partes[2]);
            if (!MessageDigest.isEqual(esperado, recebido)) {
                return Optional.empty();
            }
            JsonNode cabecalho = mapper.readTree(Base64.getUrlDecoder().decode(partes[0]));
            if (!"HS256".equals(cabecalho.path("alg").asText())) {
                return Optional.empty();
            }
            JsonNode corpo = mapper.readTree(Base64.getUrlDecoder().decode(partes[1]));
            if (!corpo.hasNonNull("sub") || !corpo.hasNonNull("cargo") || !corpo.hasNonNull("exp")) {
                return Optional.empty();
            }
            if (corpo.get("exp").asLong() <= relogio.instant().getEpochSecond()) {
                return Optional.empty();
            }
            return Optional.of(new UsuarioLogado(Long.parseLong(corpo.get("sub").asText()), null, null,
                    Perfil.valueOf(corpo.get("cargo").asText())));
        } catch (Exception e) {
            // assinatura malformada, base64 invalido, JSON invalido, sub nao numerico, perfil desconhecido
            return Optional.empty();
        }
    }

    private byte[] assinar(String conteudo) throws GeneralSecurityException {
        Mac mac = Mac.getInstance(ALGORITMO);
        mac.init(new SecretKeySpec(segredo, ALGORITMO));
        return mac.doFinal(conteudo.getBytes(StandardCharsets.UTF_8));
    }

    public record TokenEmitido(String valor, Instant expiraEm) {
    }
}
