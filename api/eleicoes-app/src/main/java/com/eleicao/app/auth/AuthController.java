package com.eleicao.app.auth;

import com.eleicao.app.auth.AuthDtos.LoginRequest;
import com.eleicao.app.auth.AuthDtos.LoginResponse;
import com.eleicao.app.auth.AuthDtos.UsuarioResumo;
import com.eleicao.app.erro.NegocioException;
import com.eleicao.app.usuario.Usuario;
import com.eleicao.app.usuario.UsuarioRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Autenticacao")
@RestController
@RequestMapping("/auth")
public class AuthController {

    private final UsuarioRepository usuarios;
    private final PasswordEncoder encoder;
    private final TokenService tokens;

    public AuthController(UsuarioRepository usuarios, PasswordEncoder encoder, TokenService tokens) {
        this.usuarios = usuarios;
        this.encoder = encoder;
        this.tokens = tokens;
    }

    @Operation(summary = "Login",
            description = "Confere a senha e devolve um token valido por algumas horas. "
                    + "O mesmo token e aceito pela urna (porta 8081), mesmo com este servico parado.")
    @SecurityRequirements
    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest pedido) {
        // a mesma mensagem para login e senha errados evita revelar quais logins existem
        Usuario usuario = usuarios.findByLogin(pedido.login())
                .filter(u -> encoder.matches(pedido.senha(), u.getSenhaHash()))
                .orElseThrow(() -> NegocioException.naoAutenticado("Login ou senha invalidos"));
        TokenService.TokenEmitido token = tokens.emitir(usuario);
        return new LoginResponse(token.valor(), "Bearer", token.expiraEm(),
                new UsuarioResumo(usuario.getId(), usuario.getNome(), usuario.getPerfil()));
    }
}
