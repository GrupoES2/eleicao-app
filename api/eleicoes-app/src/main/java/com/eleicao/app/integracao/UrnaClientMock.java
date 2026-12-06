package com.eleicao.app.integracao;

import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Map;

/**
 * DUBLÊ DA URNA PARA DESENVOLVIMENTO.
 * Como a urna real está fora do ar, isso substitui as respostas para o front não dar erro 503.
 */
@Component
@Primary // Faz o Spring usar este em vez do real
@Profile("!producao") // Ativo só fora de produção
public class UrnaClientMock extends UrnaClient {

    public UrnaClientMock(UrnaProperties propriedades) {
        super(propriedades);
    }

    @Override
    public boolean enviar(TipoEvento tipo, Long entidadeId, String payload, Instant ocorridoEm) {
        // Finge que enviou o evento com sucesso
        return true; 
    }

    @Override
    public boolean candidatoPossuiVotos(Long candidatoId) {
        // Finge que o candidato NÃO tem votos (para você conseguir excluir)
        return false; 
    }
   @Override
    public ContagemUrna contagem(Long eleicaoId) {
    return new ContagemUrna(null, Map.of(1L, 150L, 2L, 80L)); 
}
}