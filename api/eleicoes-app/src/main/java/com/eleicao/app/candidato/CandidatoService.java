package com.eleicao.app.candidato;

import com.eleicao.app.candidato.CandidatoDtos.CandidatoRequest;
import com.eleicao.app.candidato.CandidatoDtos.CandidatoResponse;
import com.eleicao.app.eleicao.Eleicao;
import com.eleicao.app.eleicao.EleicaoRepository;
import com.eleicao.app.eleicao.StatusEleicao;
import com.eleicao.app.erro.NegocioException;
import com.eleicao.app.integracao.EventoUrnaService;
import com.eleicao.app.integracao.UrnaClient;
import com.eleicao.app.usuario.UsuarioRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;

@Service
public class CandidatoService {

    private final CandidatoRepository candidatos;
    private final EleicaoRepository eleicoes;
    private final UsuarioRepository usuarios;
    private final PasswordEncoder encoder;
    private final EventoUrnaService eventos;
    private final UrnaClient urna;
    private final TransactionTemplate transacao;

    public CandidatoService(CandidatoRepository candidatos, EleicaoRepository eleicoes, UsuarioRepository usuarios,
                            PasswordEncoder encoder, EventoUrnaService eventos, UrnaClient urna,
                            PlatformTransactionManager gerenteTransacao) {
        this.candidatos = candidatos;
        this.eleicoes = eleicoes;
        this.usuarios = usuarios;
        this.encoder = encoder;
        this.eventos = eventos;
        this.urna = urna;
        this.transacao = new TransactionTemplate(gerenteTransacao);
    }

    @Transactional
    public CandidatoResponse cadastrar(CandidatoRequest pedido) {
        if (pedido.senha() == null || pedido.senha().isBlank()) {
            throw new NegocioException(HttpStatus.BAD_REQUEST, "senha e obrigatoria no cadastro");
        }
        Eleicao eleicao = eleicaoAgendada(pedido.eleicaoId());
        if (usuarios.existsByLogin(pedido.login())) {
            throw NegocioException.conflito("Ja existe um usuario com este login");
        }
        if (candidatos.existsByEleicaoIdAndCargoAndNumero(eleicao.getId(), pedido.cargo(), pedido.numero())) {
            throw NegocioException.conflito("Ja existe um candidato com este numero neste cargo e eleicao");
        }
        Candidato candidato = candidatos.save(new Candidato(pedido.nome(), pedido.login(),
                encoder.encode(pedido.senha()), pedido.numero(), pedido.partido(), pedido.cargo(), eleicao));
        eventos.candidatoAtualizado(candidato);
        return CandidatoResponse.de(candidato);
    }

    @Transactional(readOnly = true)
    public List<CandidatoResponse> listar(Long eleicaoId, TipoCandidato cargo) {
        return candidatos.filtrar(eleicaoId, cargo).stream().map(CandidatoResponse::de).toList();
    }

    @Transactional(readOnly = true)
    public CandidatoResponse buscar(Long id) {
        return CandidatoResponse.de(carregar(id));
    }

    @Transactional
    public CandidatoResponse alterar(Long id, CandidatoRequest pedido) {
        Candidato candidato = carregar(id);
        boolean mudouDisputa = candidato.getNumero() != pedido.numero()
                || candidato.getCargo() != pedido.cargo()
                || !candidato.getEleicao().getId().equals(pedido.eleicaoId());

        // depois que a eleicao sai de AGENDADA, so nome, partido e credenciais podem mudar
        if (mudouDisputa) {
            if (candidato.getEleicao().getStatus() != StatusEleicao.AGENDADA) {
                throw NegocioException.conflito("Numero, cargo e eleicao nao podem mudar depois que a eleicao foi aberta");
            }
            Eleicao eleicao = eleicaoAgendada(pedido.eleicaoId());
            if (candidatos.existsByEleicaoIdAndCargoAndNumeroAndIdNot(eleicao.getId(), pedido.cargo(), pedido.numero(), id)) {
                throw NegocioException.conflito("Ja existe um candidato com este numero neste cargo e eleicao");
            }
            candidato.setNumero(pedido.numero());
            candidato.setCargo(pedido.cargo());
            candidato.setEleicao(eleicao);
        }
        if (usuarios.existsByLoginAndIdNot(pedido.login(), id)) {
            throw NegocioException.conflito("Ja existe um usuario com este login");
        }
        candidato.setNome(pedido.nome());
        candidato.setLogin(pedido.login());
        candidato.setPartido(pedido.partido());
        if (pedido.senha() != null && !pedido.senha().isBlank()) {
            candidato.setSenhaHash(encoder.encode(pedido.senha()));
        }
        candidatos.save(candidato);
        eventos.candidatoAtualizado(candidato);
        return CandidatoResponse.de(candidato);
    }

    /**
     * Exclui o candidato somente se a urna confirmar que ele nao recebeu voto. Sem resposta da urna,
     * a exclusao e recusada (503): apagar quem ja recebeu voto perderia o resultado. A consulta fica
     * fora da transacao para nao segurar conexao do banco enquanto espera a rede.
     */
    public void excluir(Long id) {
        Candidato candidato = carregar(id);
        if (candidato.getEleicao().getStatus() == StatusEleicao.ENCERRADA) {
            throw NegocioException.conflito("Nao e possivel excluir candidato de eleicao encerrada");
        }
        if (urna.candidatoPossuiVotos(id)) {
            throw NegocioException.conflito("Candidato ja recebeu votos e nao pode ser excluido");
        }
        transacao.executeWithoutResult(status -> {
            candidatos.deleteById(id);
            eventos.candidatoRemovido(id);
        });
    }

    private Candidato carregar(Long id) {
        return candidatos.buscarComEleicao(id)
                .orElseThrow(() -> NegocioException.naoEncontrado("Candidato nao encontrado"));
    }

    private Eleicao eleicaoAgendada(Long eleicaoId) {
        Eleicao eleicao = eleicoes.findById(eleicaoId)
                .orElseThrow(() -> NegocioException.naoEncontrado("Eleicao nao encontrada"));
        if (eleicao.getStatus() != StatusEleicao.AGENDADA) {
            throw NegocioException.conflito("So e possivel associar candidatos a uma eleicao AGENDADA");
        }
        return eleicao;
    }
}
