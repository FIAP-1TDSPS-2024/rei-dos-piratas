package br.com.fiap.rei_dos_piratas.infrastructure.api_rest;

import br.com.fiap.rei_dos_piratas.interfaces.controller.AuthController;
import br.com.fiap.rei_dos_piratas.interfaces.dto.usuarios.*;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Autenticação", description = "Login, cadastro, renovação e logout da sessão atual")
@RestController
@RequestMapping("/auth")
public class AuthRestController {
    private final AuthController controller;
    public AuthRestController(AuthController controller) { this.controller = controller; }

    @Operation(summary = "Login", description = "Cria uma sessao e retorna access token e refresh token")
    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(controller.login(request));
    }

    @Operation(summary = "Cadastro de cliente", description = "Cria o cliente pendente e envia o link de "
            + "confirmacao para o e-mail. Nao abre sessao: o login responde 403 ate o e-mail ser confirmado")
    @PostMapping("/cadastro")
    public ResponseEntity<CadastroResponse> cadastro(@Valid @RequestBody ClienteInDto request) {
        return ResponseEntity.status(201).cacheControl(CacheControl.noStore()).body(controller.cadastrar(request));
    }

    @Operation(summary = "Reenviar confirmacao de e-mail", description = "Envia um novo link e invalida os "
            + "anteriores. Responde 202 exista ou nao a conta; pedidos a menos de 1 minuto do ultimo link sao ignorados")
    @PostMapping("/confirmacao-email/reenviar")
    public ResponseEntity<CadastroResponse> reenviarConfirmacao(@Valid @RequestBody ReenvioConfirmacaoRequest request) {
        controller.reenviarConfirmacao(request.email());
        return ResponseEntity.accepted().cacheControl(CacheControl.noStore())
                .body(new CadastroResponse("Se houver um cadastro aguardando confirmação para esse e-mail, "
                        + "enviaremos um novo link."));
    }

    @Operation(summary = "Esqueci minha senha", description = "Envia ao cliente um link de uso unico, valido por "
            + "60 minutos, para criar uma senha nova. Responde 202 exista ou nao a conta; pedidos a menos de 1 minuto "
            + "do ultimo link sao ignorados")
    @PostMapping("/senha/recuperar")
    public ResponseEntity<CadastroResponse> recuperarSenha(@Valid @RequestBody RecuperacaoSenhaRequest request) {
        controller.solicitarRedefinicaoSenha(request.email());
        return ResponseEntity.accepted().cacheControl(CacheControl.noStore())
                .body(new CadastroResponse("Se houver uma conta com esse e-mail, enviaremos um link para criar "
                        + "uma senha nova."));
    }

    @Operation(summary = "Redefinir senha", description = "Troca a senha pelo token do link, encerra todas as "
            + "sessoes abertas do cliente e confirma o e-mail pendente. Link invalido, expirado ou usado: 400")
    @PostMapping("/senha/redefinir")
    public ResponseEntity<Void> redefinirSenha(@Valid @RequestBody RedefinicaoSenhaRequest request) {
        controller.redefinirSenha(request.token(), request.senha());
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }

    @Operation(summary = "Renovar autenticacao", description = "Rotaciona o refresh token sem estender o prazo da sessao")
    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refresh(@Valid @RequestBody RefreshRequest request) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(controller.renovar(request.refreshToken()));
    }

    @Operation(summary = "Logout", description = "Revoga somente a sessao autenticada")
    @PostMapping("/logout")
    public ResponseEntity<Void> logout() {
        controller.logout();
        return ResponseEntity.ok().build();
    }
}
