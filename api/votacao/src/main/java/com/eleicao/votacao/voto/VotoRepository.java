package com.eleicao.votacao.voto;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface VotoRepository extends JpaRepository<Voto, String> {

    boolean existsByCandidatoId(Long candidatoId);

    @Query("select v.candidatoId, count(v) from Voto v where v.eleicaoId = :eleicaoId group by v.candidatoId")
    List<Object[]> contarPorCandidato(@Param("eleicaoId") Long eleicaoId);
}
