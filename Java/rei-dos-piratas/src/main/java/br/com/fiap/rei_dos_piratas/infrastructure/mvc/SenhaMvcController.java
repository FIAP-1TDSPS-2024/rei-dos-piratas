package br.com.fiap.rei_dos_piratas.infrastructure.mvc;

import br.com.fiap.rei_dos_piratas.domain.exceptions.TokenInvalidoException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.ValidacaoException;
import br.com.fiap.rei_dos_piratas.interfaces.controller.AuthController;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * "Esqueci minha senha" do cliente na web. A pagina do link recebe o token na URL: ele so vai para o campo oculto
 * do formulario, a resposta nao fica em cache e o Referer nao sai para outros sites (same-origin; no-referrer
 * anularia o Origin do POST do formulario). Nada de token ou senha em flash, log ou mensagem.
 */
@Controller
public class SenhaMvcController {

    static final String SENHAS_DIFERENTES = "As senhas não conferem.";

    private final AuthController controller;

    public SenhaMvcController(AuthController controller) {
        this.controller = controller;
    }

    @GetMapping("/web/senha/esqueci")
    public String esqueciPage(@RequestParam(value = "enviado", required = false) String enviado, Model model) {
        model.addAttribute("enviado", enviado != null);
        return "senha-esqueci";
    }

    /** Mesma resposta exista ou nao a conta (nao revela cadastros). */
    @PostMapping("/web/senha/esqueci")
    public String solicitar(@RequestParam(value = "email", required = false) String email) {
        controller.solicitarRedefinicaoSenha(email);
        return "redirect:/web/senha/esqueci?enviado";
    }

    @GetMapping("/web/senha/redefinir")
    public String redefinirPage(@RequestParam(value = "token", required = false) String token,
                                Model model, HttpServletResponse response) {
        protegerPagina(response);
        boolean valido = token != null && !token.isBlank() && controller.linkRedefinicaoSenhaValido(token);
        return formulario(model, valido ? token : null, null);
    }

    @PostMapping("/web/senha/redefinir")
    public String redefinir(@RequestParam(value = "token", required = false) String token,
                            @RequestParam(value = "senha", required = false) String senha,
                            @RequestParam(value = "confirmacao", required = false) String confirmacao,
                            Model model, HttpServletResponse response) {
        protegerPagina(response);
        if (senha == null || !senha.equals(confirmacao)) {
            return formulario(model, token, SENHAS_DIFERENTES);
        }
        try {
            controller.redefinirSenha(token, senha);
            return "redirect:/web/login?senhaRedefinida";
        } catch (ValidacaoException e) {
            String mensagem = e.getErros().getOrDefault("senha", "Informe uma senha válida.");
            return formulario(model, token, mensagem);
        } catch (TokenInvalidoException e) {
            return formulario(model, null, null);
        }
    }

    /** Sem token: o link e invalido e a pagina so oferece pedir outro. */
    private String formulario(Model model, String token, String erro) {
        model.addAttribute("linkValido", token != null);
        model.addAttribute("token", token);
        model.addAttribute("erro", erro);
        return "senha-redefinir";
    }

    private static void protegerPagina(HttpServletResponse response) {
        response.setHeader("Referrer-Policy", "same-origin");
        response.setHeader("Cache-Control", "no-store");
    }
}
