package com.eleicao.app.voto;

import org.springframework.data.jpa.repository.JpaRepository;

public interface VotoRepository extends JpaRepository<Voto, Long> {
    boolean existsByEleicaoIdAndEleitorIdAndCargo(Long eleicaoId, Long eleitorId, String cargo);
    java.util.List<Voto> findByEleicaoId(Long eleicaoId);
    java.util.List<Voto> findAll(); 
}