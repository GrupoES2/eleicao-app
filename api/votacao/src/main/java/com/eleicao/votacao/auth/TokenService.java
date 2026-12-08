package com.eleicao.votacao.auth;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Clock;
import java.util.Base64;
import java.util.Optional;

/**
 * Valida o token HS256 emitido pelo monolito, sem chamar nenhum outro servico.
 * Claims: {@code sub} = id do usuario, {@code cargo} = perfil do usuario, {@code exp} = expiracao em segundos.
 */
@Service
public class TokenService {

    private static final String ALGORITMO = "HmacSHA256";

    private final byte[] segredo;
    private final ObjectMapper mapper;
    private final Clock relogio;

    public TokenService(TokenProperties propriedades, ObjectMapper mapper, Clock relogio) {
        this.segredo = propriedades.segredo().getBytes(StandardCharsets.UTF_8);
        this.mapper = mapper;
        this.relogio = relogio;
    }

    public Optional<UsuarioAutenticado> validar(String token) {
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
            return Optional.of(new UsuarioAutenticado(Long.parseLong(corpo.get("sub").asText()), corpo.get("cargo").asText()));
        } catch (Exception e) {
            // assinatura malformada, base64 invalido, JSON invalido, sub nao numerico
            return Optional.empty();
        }
    }

    private byte[] assinar(String conteudo) throws GeneralSecurityException {
        Mac mac = Mac.getInstance(ALGORITMO);
        mac.init(new SecretKeySpec(segredo, ALGORITMO));
        return mac.doFinal(conteudo.getBytes(StandardCharsets.UTF_8));
    }
}
