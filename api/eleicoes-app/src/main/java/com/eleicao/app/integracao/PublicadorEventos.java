package com.eleicao.app.integracao;

import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Entrega eventos pendentes a urna, em ordem. A cada ciclo envia ate {@code lote} eventos; qualquer falha
 * interrompe o lote e o evento continua na fila. Alem do ciclo fixo, tenta entregar logo apos cada commit,
 * para que uma abertura ou encerramento nao espere o proximo ciclo.
 */
@Component
public class PublicadorEventos {

    private final EventoUrnaRepository eventos;
    private final UrnaClient urna;
    private final UrnaProperties propriedades;
    private final ReentrantLock trava = new ReentrantLock();
    private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "publicador-urna");
        t.setDaemon(true);
        return t;
    });

    public PublicadorEventos(EventoUrnaRepository eventos, UrnaClient urna, UrnaProperties propriedades) {
        this.eventos = eventos;
        this.urna = urna;
        this.propriedades = propriedades;
    }

    @Scheduled(fixedDelayString = "${urna.publicador.intervalo-ms}")
    public void ciclo() {
        if (propriedades.publicador().ativo()) {
            publicarPendentes();
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void aoEnfileirar(EventoUrnaService.EventoEnfileirado evento) {
        if (propriedades.publicador().ativo()) {
            executor.execute(this::publicarPendentes);
        }
    }

    /** Envia o proximo lote. Devolve quantos eventos foram entregues. */
    public int publicarPendentes() {
        if (!trava.tryLock()) {
            return 0; // outra entrega em andamento; os eventos seguem na fila
        }
        try {
            List<EventoUrna> lote = eventos.findByPublicadoFalseOrderByIdAsc(
                    PageRequest.of(0, propriedades.publicador().lote()));
            int entregues = 0;
            for (EventoUrna evento : lote) {
                boolean ok = urna.enviar(evento.getTipo(), evento.getEntidadeId(), evento.getPayload(),
                        evento.getOcorridoEm());
                if (!ok) {
                    break; // preserva a ordem: nenhum evento passa na frente de um que falhou
                }
                evento.marcarPublicado();
                eventos.save(evento);
                entregues++;
            }
            return entregues;
        } finally {
            trava.unlock();
        }
    }
}
