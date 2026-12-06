package com.eleicao.app.eleicao;

import com.eleicao.app.eleicao.EleicaoDtos.EleicaoRequest;
import com.eleicao.app.eleicao.EleicaoDtos.EleicaoResponse;
import com.eleicao.app.erro.NegocioException;
import com.eleicao.app.integracao.EventoUrnaService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Ciclo de vida da eleicao: AGENDADA, ABERTA, ENCERRADA. Cada mudanca vira evento para a urna. */
@Service
public class EleicaoService {

    private final EleicaoRepository eleicoes;
    private final EventoUrnaService eventos;

    public EleicaoService(EleicaoRepository eleicoes, EventoUrnaService eventos) {
        this.eleicoes = eleicoes;
        this.eventos = eventos;
    }

    @Transactional
    public EleicaoResponse cadastrar(EleicaoRequest pedido) {
        Eleicao eleicao = eleicoes.save(new Eleicao(pedido.data(), pedido.turno(),
                pedido.horarioAbertura(), pedido.horarioEncerramento()));
        eventos.eleicaoAtualizada(eleicao);
        return EleicaoResponse.de(eleicao);
    }

    @Transactional(readOnly = true)
    public List<EleicaoResponse> listar() {
        return eleicoes.findAllByOrderByDataDescIdDesc().stream().map(EleicaoResponse::de).toList();
    }

    @Transactional(readOnly = true)
    public EleicaoResponse consultar(Long id) {
        return EleicaoResponse.de(carregar(id));
    }

    @Transactional
    public EleicaoResponse alterar(Long id, EleicaoRequest pedido) {
        Eleicao eleicao = carregar(id);
        eleicao.definirPeriodo(pedido.data(), pedido.turno(), pedido.horarioAbertura(), pedido.horarioEncerramento());
        eventos.eleicaoAtualizada(eleicao);
        return EleicaoResponse.de(eleicao);
    }

    @Transactional
    public EleicaoResponse abrir(Long id) {
        Eleicao eleicao = carregar(id);
        eleicao.abrir();
        eventos.eleicaoAtualizada(eleicao);
        return EleicaoResponse.de(eleicao);
    }

    @Transactional
    public EleicaoResponse encerrar(Long id) {
        Eleicao eleicao = carregar(id);
        eleicao.encerrar();
        eventos.eleicaoAtualizada(eleicao);
        return EleicaoResponse.de(eleicao);
    }

    private Eleicao carregar(Long id) {
        return eleicoes.findById(id).orElseThrow(() -> NegocioException.naoEncontrado("Eleicao nao encontrada"));
    }

   @Transactional
    public void excluir(Long id) {
    Eleicao eleicao = carregar(id);

    if (eleicao.getStatus() != StatusEleicao.AGENDADA) {
        throw NegocioException.conflito("Não é possível excluir uma eleição que já foi aberta ou encerrada.");
    }

    eventos.eleicaoAtualizada(eleicao);
    eleicoes.delete(eleicao);
}
}
