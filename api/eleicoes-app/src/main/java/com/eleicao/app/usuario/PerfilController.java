package com.eleicao.app.usuario;

import com.eleicao.app.auth.TokenService;
import com.eleicao.app.erro.NegocioException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@Tag(name = "Perfil", description = "Atualizacao do proprio perfil do usuario logado.")
@RestController
@RequestMapping("/perfil")
public class PerfilController {

    private final UsuarioRepository usuarios;
    private final PasswordEncoder encoder;
    private final TokenService tokenService;

    public PerfilController(UsuarioRepository usuarios, PasswordEncoder encoder, TokenService tokenService) {
        this.usuarios = usuarios;
        this.encoder = encoder;
        this.tokenService = tokenService;
    }

    @Operation(summary = "Atualizar meu perfil", description = "Senha vazia mantem a atual.")
    @PutMapping
    @Transactional
    public Map<String, Object> atualizar(@Valid @RequestBody PerfilAtualizacaoRequest pedido, HttpServletRequest request) {
        String authHeader = request.getHeader("Authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            throw NegocioException.conflito("Token nao enviado");
        }
        
        String token = authHeader.substring(7); // Tira o "Bearer "
        
        // Usa o método validar do seu TokenService
        var usuarioLogado = tokenService.validar(token)
                .orElseThrow(() -> NegocioException.conflito("Token invalido ou expirado"));

        // Pega o ID do usuário logado
        Long idLogado = usuarioLogado.id();

        Usuario usuario = usuarios.findById(idLogado)
                .orElseThrow(() -> NegocioException.naoEncontrado("Usuario nao encontrado no banco"));

        if (usuarios.existsByLoginAndIdNot(pedido.login(), usuario.getId())) {
            throw NegocioException.conflito("Ja existe um usuario com este login");
        }

        usuario.setNome(pedido.nome());
        usuario.setLogin(pedido.login());
        if (pedido.senha() != null && !pedido.senha().isBlank()) {
            usuario.setSenhaHash(encoder.encode(pedido.senha()));
        }
        usuarios.save(usuario);

        return Map.of("id", usuario.getId(), "nome", usuario.getNome(),
                "login", usuario.getLogin(), "perfil", usuario.getPerfil().name());
    }
}