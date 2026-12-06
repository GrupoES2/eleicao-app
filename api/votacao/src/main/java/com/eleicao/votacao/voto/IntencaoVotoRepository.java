package com.eleicao.votacao.voto;

import com.eleicao.votacao.TipoCandidato;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface IntencaoVotoRepository extends JpaRepository<IntencaoVoto, Long> {

    Optional<IntencaoVoto> findByEleitorIdAndEleicaoIdAndCargo(Long eleitorId, Long eleicaoId, TipoCandidato cargo);
}
