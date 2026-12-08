package com.eleicao.app.eleitor;

import com.eleicao.app.eleitor.EleitorDtos.EleitorRequest;
import com.eleicao.app.eleitor.EleitorDtos.EleitorResponse;
import com.eleicao.app.erro.NegocioException;
import com.eleicao.app.integracao.EventoUrnaService;
import com.eleicao.app.usuario.UsuarioRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class EleitorService {

    private final EleitorRepository eleitores;
    private final UsuarioRepository usuarios;
    private final PasswordEncoder encoder;
    private final EventoUrnaService eventos;

    public EleitorService(EleitorRepository eleitores, UsuarioRepository usuarios, PasswordEncoder encoder,
                          EventoUrnaService eventos) {
        this.eleitores = eleitores;
        this.usuarios = usuarios;
        this.encoder = encoder;
        this.eventos = eventos;
    }

    @Transactional
    public EleitorResponse cadastrar(EleitorRequest pedido) {
        if (pedido.senha() == null || pedido.senha().isBlank()) {
            throw new NegocioException(HttpStatus.BAD_REQUEST, "senha e obrigatoria no cadastro");
        }
        if (usuarios.existsByLogin(pedido.login())) {
            throw NegocioException.conflito("Ja existe um usuario com este login");
        }
        if (eleitores.existsByTituloEleitor(pedido.tituloEleitor())) {
            throw NegocioException.conflito("Ja existe um eleitor com este titulo");
        }
        Eleitor eleitor = eleitores.save(new Eleitor(pedido.nome(), pedido.login(),
                encoder.encode(pedido.senha()), pedido.tituloEleitor()));
        eventos.eleitorAtualizado(eleitor.getId());
        return EleitorResponse.de(eleitor);
    }

    @Transactional(readOnly = true)
    public List<EleitorResponse> listar() {
        return eleitores.findAll().stream().map(EleitorResponse::de).toList();
    }

    @Transactional(readOnly = true)
    public EleitorResponse buscar(Long id) {
        return EleitorResponse.de(carregar(id));
    }

    @Transactional
    public EleitorResponse alterar(Long id, EleitorRequest pedido) {
        Eleitor eleitor = carregar(id);
        if (usuarios.existsByLoginAndIdNot(pedido.login(), id)) {
            throw NegocioException.conflito("Ja existe um usuario com este login");
        }
        if (eleitores.existsByTituloEleitorAndIdNot(pedido.tituloEleitor(), id)) {
            throw NegocioException.conflito("Ja existe um eleitor com este titulo");
        }
        eleitor.setNome(pedido.nome());
        eleitor.setLogin(pedido.login());
        eleitor.setTituloEleitor(pedido.tituloEleitor());
        if (pedido.senha() != null && !pedido.senha().isBlank()) {
            eleitor.setSenhaHash(encoder.encode(pedido.senha()));
        }
        eleitores.save(eleitor);
        eventos.eleitorAtualizado(id);
        return EleitorResponse.de(eleitor);
    }

    @Transactional
    public void excluir(Long id) {
        Eleitor eleitor = carregar(id);
        eleitores.delete(eleitor);
        eventos.eleitorRemovido(id);
    }

    private Eleitor carregar(Long id) {
        return eleitores.findById(id).orElseThrow(() -> NegocioException.naoEncontrado("Eleitor nao encontrado"));
    }
}
