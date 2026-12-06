package com.eleicao.votacao.replica;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CandidatoLocalRepository extends JpaRepository<CandidatoLocal, Long> {

    List<CandidatoLocal> findByEleicaoIdAndRemovidoFalseOrderByCargoAscNumeroAsc(Long eleicaoId);
}
