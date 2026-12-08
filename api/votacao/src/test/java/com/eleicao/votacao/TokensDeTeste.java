package com.eleicao.votacao;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/** Fabrica tokens HS256 como o monolito faz, para os testes da urna nao dependerem dele. */
public final class TokensDeTeste {

    private static final Base64.Encoder B64 = Base64.getUrlEncoder().withoutPadding();

    private TokensDeTeste() {
    }

    public static String gerar(String segredo, long usuarioId, String perfil, long expiraEmSegundos) {
        String cabecalho = B64.encodeToString("{\"alg\":\"HS256\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8));
        return assinado(segredo, cabecalho, usuarioId, perfil, expiraEmSegundos);
    }

    public static String gerarComAlgoritmo(String segredo, String algoritmo, long usuarioId, String perfil,
                                           long expiraEmSegundos) {
        String cabecalho = B64.encodeToString(("{\"alg\":\"" + algoritmo + "\"}").getBytes(StandardCharsets.UTF_8));
        return assinado(segredo, cabecalho, usuarioId, perfil, expiraEmSegundos);
    }

    public static long daquiAUmaHora() {
        return System.currentTimeMillis() / 1000 + 3600;
    }

    private static String assinado(String segredo, String cabecalho, long usuarioId, String perfil, long exp) {
        String corpo = B64.encodeToString(String.format("{\"sub\":\"%d\",\"cargo\":\"%s\",\"exp\":%d}",
                usuarioId, perfil, exp).getBytes(StandardCharsets.UTF_8));
        String conteudo = cabecalho + "." + corpo;
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(segredo.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return conteudo + "." + B64.encodeToString(mac.doFinal(conteudo.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
