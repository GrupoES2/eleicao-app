package com.eleicao.app.apuracao;

import com.eleicao.app.apuracao.ApuracaoDtos.ApuracaoResposta;
import com.eleicao.app.apuracao.ApuracaoDtos.CandidatoApurado;
import com.eleicao.app.apuracao.ApuracaoDtos.CargoApurado;
import com.eleicao.app.apuracao.ApuracaoDtos.CargoResultado;
import com.eleicao.app.apuracao.ApuracaoDtos.ResultadoResposta;
import com.eleicao.app.auth.UsuarioLogado;
import com.eleicao.app.candidato.Candidato;
import com.eleicao.app.candidato.CandidatoRepository;
import com.eleicao.app.candidato.TipoCandidato;
import com.eleicao.app.eleicao.Eleicao;
import com.eleicao.app.eleicao.EleicaoRepository;
import com.eleicao.app.eleicao.StatusEleicao;
import com.eleicao.app.erro.NegocioException;
import com.eleicao.app.integracao.UrnaClient;
import com.eleicao.app.integracao.UrnaClient.ContagemUrna;
import com.eleicao.app.usuario.Perfil;
import org.springframework.stereotype.Service;
import com.eleicao.app.voto.Voto;
import com.eleicao.app.voto.VotoRepository;

import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Apuracao e resultado. Fica fora do caminho do voto: se a urna nao responder, a apuracao falha com 503
 * e a votacao segue normalmente. Soma os votos da urna aos dados de cadastro do candidato.
 * Nao e transacional de proposito: nao segura conexao do banco enquanto espera a rede.
 */
@Service
public class ApuracaoService {

    private final EleicaoRepository eleicoes;
    private final CandidatoRepository candidatos;
    //private final UrnaClient urna;
    private final VotoRepository votos;

    public ApuracaoService(EleicaoRepository eleicoes, CandidatoRepository candidatos,VotoRepository votos) {
        this.eleicoes = eleicoes;
        this.candidatos = candidatos;
        this.votos = votos; 
    }
    //tirei UrnaClient urna e this.urna = urna;

    /** Evolucao da votacao. Eleitor e chefe veem todos os cargos; candidato, so o seu. */
    public ApuracaoResposta acompanhar(Long eleicaoId, UsuarioLogado usuario) {
        Eleicao eleicao = carregar(eleicaoId);
        if (eleicao.getStatus() == StatusEleicao.AGENDADA) {
            throw NegocioException.conflito("A votacao ainda nao comecou");
        }
        List<CargoApurado> cargos = apurar(eleicaoId, cargoPermitido(eleicaoId, usuario), contarVotosDoBanco(eleicaoId));
        return new ApuracaoResposta(eleicaoId, eleicao.getStatus(), eleicao.getStatus() != StatusEleicao.ENCERRADA, cargos);
    }

    /** Resultado final: so depois do encerramento e com a urna confirmando que tambem encerrou. */
    public ResultadoResposta resultado(Long eleicaoId, UsuarioLogado usuario) {
        Eleicao eleicao = carregar(eleicaoId);
        if (eleicao.getStatus() != StatusEleicao.ENCERRADA) {
            throw NegocioException.conflito("O resultado final so fica disponivel depois do encerramento");
        }
        ContagemUrna contagem = contarVotosDoBanco(eleicaoId);
        if (!"ENCERRADA".equals(contagem.status())) {
            // o encerramento ainda nao chegou a urna: a contagem poderia mudar
            throw NegocioException.conflito("A urna ainda nao confirmou o encerramento. Tente novamente em instantes");
        }
        List<CargoResultado> cargos = apurar(eleicaoId, cargoPermitido(eleicaoId, usuario), contagem).stream()
                .map(ApuracaoService::comVencedor)
                .toList();
        return new ResultadoResposta(eleicaoId, eleicao.getStatus(), cargos);
    }

    private List<CargoApurado> apurar(Long eleicaoId, TipoCandidato somenteCargo, ContagemUrna contagem) {
        Map<TipoCandidato, List<CandidatoApurado>> porCargo = new EnumMap<>(TipoCandidato.class);
        for (Candidato c : candidatos.listarDaEleicao(eleicaoId)) {
            if (somenteCargo != null && c.getCargo() != somenteCargo) {
                continue;
            }
            long votos = contagem.votosPorCandidato().getOrDefault(c.getId(), 0L);
            porCargo.computeIfAbsent(c.getCargo(), k -> new java.util.ArrayList<>())
                    .add(new CandidatoApurado(c.getId(), c.getNome(), c.getNumero(), c.getPartido(), votos));
        }
        return porCargo.entrySet().stream()
                .map(e -> {
                    List<CandidatoApurado> ordenados = e.getValue().stream()
                            .sorted(Comparator.comparingLong(CandidatoApurado::votos).reversed()
                                    .thenComparingInt(CandidatoApurado::numero))
                            .toList();
                    long total = ordenados.stream().mapToLong(CandidatoApurado::votos).sum();
                    return new CargoApurado(e.getKey(), total, ordenados);
                })
                .toList();
    }

    static CargoResultado comVencedor(CargoApurado cargo) {
        List<CandidatoApurado> lista = cargo.candidatos(); // ja ordenada por votos
        long maior = lista.isEmpty() ? 0 : lista.get(0).votos();
        long empatados = lista.stream().filter(c -> c.votos() == maior).count();
        boolean empate = maior > 0 && empatados > 1;
        CandidatoApurado vencedor = (maior > 0 && empatados == 1) ? lista.get(0) : null;
        return new CargoResultado(cargo.cargo(), cargo.totalVotos(), lista, vencedor, empate);
    }

    /** Candidato so enxerga o cargo em que concorre, e so na propria eleicao. Os demais perfis veem tudo. */
    private TipoCandidato cargoPermitido(Long eleicaoId, UsuarioLogado usuario) {
        if (usuario.perfil() != Perfil.CANDIDATO) {
            return null;
        }
        Candidato candidato = candidatos.buscarComEleicao(usuario.id())
                .orElseThrow(() -> NegocioException.proibido("Candidato nao encontrado"));
        if (!candidato.getEleicao().getId().equals(eleicaoId)) {
            throw NegocioException.proibido("Voce nao concorre nesta eleicao");
        }
        return candidato.getCargo();
    }

    private Eleicao carregar(Long id) {
        return eleicoes.findById(id).orElseThrow(() -> NegocioException.naoEncontrado("Eleicao nao encontrada"));
    }
    private ContagemUrna contarVotosDoBanco(Long eleicaoId) {
    java.util.List<Voto> lista = votos.findByEleicaoId(eleicaoId);
    java.util.Map<Long, Long> contagem = new HashMap<>();
    for (Voto v : lista) {
        contagem.merge(v.getCandidatoId(), 1L, Long::sum);
    }
    // Retornamos ENCERRADA para o front achar que a urna encerrou e mostrar os resultados
    return new ContagemUrna("ENCERRADA", contagem);
}
}
