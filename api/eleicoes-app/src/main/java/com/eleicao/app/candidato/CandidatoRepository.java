package com.eleicao.app.candidato;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CandidatoRepository extends JpaRepository<Candidato, Long> {

    @Query("select c from Candidato c join fetch c.eleicao e "
            + "where (:eleicaoId is null or e.id = :eleicaoId) and (:cargo is null or c.cargo = :cargo) "
            + "order by e.id, c.cargo, c.numero")
    List<Candidato> filtrar(@Param("eleicaoId") Long eleicaoId, @Param("cargo") TipoCandidato cargo);

    @Query("select c from Candidato c join fetch c.eleicao where c.eleicao.id = :eleicaoId")
    List<Candidato> listarDaEleicao(@Param("eleicaoId") Long eleicaoId);

    @Query("select c from Candidato c join fetch c.eleicao where c.id = :id")
    Optional<Candidato> buscarComEleicao(@Param("id") Long id);

    boolean existsByEleicaoIdAndCargoAndNumero(Long eleicaoId, TipoCandidato cargo, int numero);

    boolean existsByEleicaoIdAndCargoAndNumeroAndIdNot(Long eleicaoId, TipoCandidato cargo, int numero, Long id);
}
