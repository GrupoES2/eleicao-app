package com.eleicao.votacao.voto;

import com.eleicao.votacao.TipoCandidato;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ParticipacaoRepository extends JpaRepository<Participacao, String> {

    boolean existsByEleitorIdAndEleicaoIdAndCargo(Long eleitorId, Long eleicaoId, TipoCandidato cargo);

    List<Participacao> findByEleitorIdAndEleicaoId(Long eleitorId, Long eleicaoId);
}
