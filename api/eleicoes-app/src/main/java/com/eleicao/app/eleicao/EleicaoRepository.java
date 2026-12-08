package com.eleicao.app.eleicao;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface EleicaoRepository extends JpaRepository<Eleicao, Long> {

    List<Eleicao> findAllByOrderByDataDescIdDesc();
}
