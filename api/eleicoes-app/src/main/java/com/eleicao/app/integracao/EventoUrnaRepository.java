package com.eleicao.app.integracao;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface EventoUrnaRepository extends JpaRepository<EventoUrna, Long> {

    List<EventoUrna> findByPublicadoFalseOrderByIdAsc(Pageable pagina);

    long countByPublicadoFalse();
}
