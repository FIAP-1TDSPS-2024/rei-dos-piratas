package br.com.fiap.rei_dos_piratas.infrastructure.mvc;

import br.com.fiap.rei_dos_piratas.domain.exceptions.TokenInvalidoException;
import br.com.fiap.rei_dos_piratas.interfaces.controller.AuthController;
import br.com.fiap.rei_dos_piratas.infrastructure.security.AuthCookieService;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;


/**
 * Controller MVC para a página de login web e redirect raiz.
 * A autenticacao web e processada pelo /web/auth/login (POST).
 */
@Controller
public class LoginMvcController {

    private final AuthController controller;
    private final AuthCookieService cookies;
    private final CsrfTokenRepository csrf;

    public LoginMvcController(AuthController controller, AuthCookieService cookies, CsrfTokenRepository csrf) {
        this.controller = controller;
        this.cookies = cookies;
        this.csrf = csrf;
    }

    /** Redireciona a raiz da aplicação para a listagem web de produtos. */
    @GetMapping("/")
    public String root() {
        return "redirect:/web/produtos";
    }

    @GetMapping("/web/login")
    public String loginPage(
            @RequestParam(value = "error", required = false) String error,
            @RequestParam(value = "logout", required = false) String logout,
            @RequestParam(value = "google", required = false) String google,
            @RequestParam(value = "confirmado", required = false) String confirmado,
            @RequestParam(value = "senhaRedefinida", required = false) String senhaRedefinida,
            Model model) {

        if (senhaRedefinida != null) {
            model.addAttribute("senhaRedefinidaMessage", "Senha alterada! Entre com a nova senha.");
        }

        if (confirmado != null) {
            model.addAttribute("confirmadoMessage", "E-mail confirmado! Entre com seu e-mail e senha.");
        }

        if (google != null) {
            model.addAttribute("googleMessage", switch (google) {
                case "expirado" -> "O login com Google expirou. Entre com o Google novamente.";
                case "recusado" -> "Não foi possível entrar com o Google. Use uma conta Google com e-mail "
                        + "verificado ou entre com e-mail e senha.";
                default -> "Não foi possível entrar com o Google. Tente novamente.";
            });
        }

        if (error != null) {
            model.addAttribute("errorMessage", "Credenciais inválidas. Verifique seu e-mail e senha.");
        }
        if (logout != null) {
            model.addAttribute("logoutMessage", "Você saiu com sucesso.");
        }
        return "login";
    }

    /** Cadastro de cliente; o envio é feito pelo web-auth.js para /web/auth/cadastro. */
    @GetMapping("/web/cadastro")
    public String cadastroPage() {
        return "cadastro";
    }

    /**
     * Link do e-mail de confirmacao. Redireciona logo (sem renderizar pagina com o token na URL, que vazaria
     * pelo Referer); link invalido, expirado ou usado leva ao pedido de um novo.
     */
    @GetMapping("/web/cadastro/confirmar")
    public String confirmarEmail(@RequestParam(value = "token", required = false) String token) {
        if (token == null || token.isBlank()) {
            return "redirect:/web/cadastro/confirmacao?link=invalido";
        }
        try {
            controller.confirmarEmail(token);
            return "redirect:/web/login?confirmado";
        } catch (TokenInvalidoException e) {
            return "redirect:/web/cadastro/confirmacao?link=invalido";
        }
    }

    /** Aviso de link enviado (depois do cadastro), link invalido ou reenvio, com o formulario de novo link. */
    @GetMapping("/web/cadastro/confirmacao")
    public String confirmacaoPage(@RequestParam(value = "enviado", required = false) String enviado,
                                  @RequestParam(value = "link", required = false) String link,
                                  @RequestParam(value = "reenviado", required = false) String reenviado,
                                  Model model) {
        model.addAttribute("enviado", enviado != null);
        model.addAttribute("linkInvalido", link != null);
        model.addAttribute("reenviado", reenviado != null);
        return "cadastro-confirmacao";
    }

    /** Mesma resposta exista ou nao a conta (nao revela cadastros). */
    @PostMapping("/web/cadastro/confirmacao/reenviar")
    public String reenviarConfirmacao(@RequestParam(value = "email", required = false) String email) {
        controller.reenviarConfirmacao(email);
        return "redirect:/web/cadastro/confirmacao?reenviado";
    }

    /**
     * Logout web: revoga a sessao persistida e apaga os cookies.
     * Chamado pelo formulário <form method="post" action="/web/logout"> da navbar.
     */
    @PostMapping("/web/logout")
    public String logout(HttpServletRequest request, HttpServletResponse response) {
        controller.logout();

        // Apaga os cookies no cliente.
        cookies.limpar(response);
        csrf.saveToken(null, request, response);

        return "redirect:/web/login?logout";
    }

    @GetMapping("/web/renovar")
    public String renovar(@RequestParam(defaultValue = "/web/produtos") String destino, Model model) {
        boolean seguro = destino.startsWith("/web/") && !destino.contains("\\")
                && !destino.contains("\r") && !destino.contains("\n")
                && !destino.startsWith("/web/renovar") && !destino.startsWith("/web/auth/");
        model.addAttribute("destino", seguro ? destino : "/web/produtos");
        return "renovar";
    }
}
