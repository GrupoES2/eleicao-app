package com.eleicao.app.integracao;

import com.eleicao.app.erro.NegocioException;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Cliente da API interna da urna. Cada chamada tem timeout curto: a urna nunca deve travar o cadastro. */
@Component
public class UrnaClient {

    private final RestClient http;

    public UrnaClient(UrnaProperties propriedades) {
        Duration timeout = Duration.ofMillis(propriedades.timeoutMs());
        HttpClient cliente = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(timeout)
                .build();
        JdkClientHttpRequestFactory fabrica = new JdkClientHttpRequestFactory(cliente);
        fabrica.setReadTimeout(timeout);
        this.http = RestClient.builder()
                .baseUrl(propriedades.url())
                .requestFactory(fabrica)
                .defaultHeader("X-Chave-Interna", propriedades.chaveInterna())
                .build();
    }

    /**
     * Entrega um evento. Devolve true se a urna respondeu 2xx ou 409 (remocao recusada: nao adianta
     * reenviar). Qualquer outra resposta, timeout ou conexao recusada devolve false e o evento fica na fila.
     */
    public boolean enviar(TipoEvento tipo, Long entidadeId, String payload, Instant ocorridoEm) {
        try {
            int status = switch (tipo) {
                case ELEICAO_ATUALIZADA -> put("/interno/eleicoes/" + entidadeId, payload);
                case ELEITOR_ATUALIZADO -> put("/interno/eleitores/" + entidadeId, payload);
                case CANDIDATO_ATUALIZADO -> put("/interno/candidatos/" + entidadeId, payload);
                case ELEITOR_REMOVIDO -> delete("/interno/eleitores/" + entidadeId, ocorridoEm);
                case CANDIDATO_REMOVIDO -> delete("/interno/candidatos/" + entidadeId, ocorridoEm);
            };
            return status / 100 == 2 || status == 409;
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** Pergunta a urna se o candidato ja recebeu voto confirmado. Sem resposta, a exclusao e recusada. */
    public boolean candidatoPossuiVotos(Long candidatoId) {
        try {
            PossuiVotos resposta = http.get()
                    .uri("/interno/candidatos/{id}/possui-votos", candidatoId)
                    .exchange((req, res) -> res.getStatusCode().is2xxSuccessful() ? res.bodyTo(PossuiVotos.class) : null);
            if (resposta == null) {
                throw indisponivel();
            }
            return resposta.possuiVotos();
        } catch (NegocioException e) {
            throw e;
        } catch (RuntimeException e) {
            throw indisponivel();
        }
    }

    /** Contagem de votos por candidato. Eleicao desconhecida pela urna devolve status DESCONHECIDA. */
    public ContagemUrna contagem(Long eleicaoId) {
        try {
            ContagemResposta resposta = http.get()
                    .uri("/interno/eleicoes/{id}/contagem", eleicaoId)
                    .exchange((req, res) -> {
                        if (res.getStatusCode().value() == 404) {
                            return new ContagemResposta("DESCONHECIDA", List.of());
                        }
                        return res.getStatusCode().is2xxSuccessful() ? res.bodyTo(ContagemResposta.class) : null;
                    });
            if (resposta == null) {
                throw NegocioException.indisponivel("Urna indisponivel: nao foi possivel apurar agora");
            }
            Map<Long, Long> votos = resposta.votos().stream()
                    .collect(Collectors.toMap(ContagemItem::candidatoId, ContagemItem::votos));
            return new ContagemUrna(resposta.status(), votos);
        } catch (NegocioException e) {
            throw e;
        } catch (RuntimeException e) {
            throw NegocioException.indisponivel("Urna indisponivel: nao foi possivel apurar agora");
        }
    }

    private int put(String caminho, String payload) {
        return http.put().uri(caminho).contentType(MediaType.APPLICATION_JSON).body(payload)
                .exchange((req, res) -> res.getStatusCode().value());
    }

    private int delete(String caminho, Instant ocorridoEm) {
        return http.delete().uri(caminho + "?ocorridoEm={em}", ocorridoEm.toString())
                .exchange((req, res) -> res.getStatusCode().value());
    }

    private static NegocioException indisponivel() {
        return NegocioException.indisponivel("Urna indisponivel: a exclusao foi recusada por seguranca");
    }

    /** Votos por id de candidato e a situacao da eleicao segundo a urna. */
    public record ContagemUrna(String status, Map<Long, Long> votosPorCandidato) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record PossuiVotos(boolean possuiVotos) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ContagemResposta(String status, List<ContagemItem> votos) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ContagemItem(Long candidatoId, long votos) {
    }
}
