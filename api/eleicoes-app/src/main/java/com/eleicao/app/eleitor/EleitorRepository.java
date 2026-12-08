package com.eleicao.app.eleitor;

import org.springframework.data.jpa.repository.JpaRepository;

public interface EleitorRepository extends JpaRepository<Eleitor, Long> {

    boolean existsByTituloEleitor(String tituloEleitor);

    boolean existsByTituloEleitorAndIdNot(String tituloEleitor, Long id);
}
