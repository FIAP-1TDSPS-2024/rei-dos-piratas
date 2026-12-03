package br.com.fiap.rei_dos_piratas.infrastructure.mvc;

import br.com.fiap.rei_dos_piratas.domain.Enum.SexoEnum;
import br.com.fiap.rei_dos_piratas.domain.exceptions.CredenciaisInvalidasException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.LoginExternoPendenteInvalidoException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.UniqueKeyDuplicatedException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.ValidacaoException;
import br.com.fiap.rei_dos_piratas.infrastructure.security.AuthCookieService;
import br.com.fiap.rei_dos_piratas.infrastructure.security.LoginExternoCookie;
import br.com.fiap.rei_dos_piratas.interfaces.controller.LoginExternoController;
import br.com.fiap.rei_dos_piratas.interfaces.dto.usuarios.AuthResponse;
import br.com.fiap.rei_dos_piratas.interfaces.dto.usuarios.CadastroLoginExternoInDto;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.time.LocalDate;

/**
 * Etapas web do login com Google depois do callback (ver LoginExternoSucessoHandler).
 * O token do login pendente vem so do cookie HttpOnly; nunca aparece na pagina nem na URL.
 */
@Controller
public class LoginExternoMvcController {
    static final String EXPIRADO = "redirect:/web/login?google=expirado";
    private static final String LOJA = "redirect:/web/produtos";

    private final LoginExternoController controller;
    private final AuthCookieService cookies;
    private final LoginExternoCookie cookiePendente;
    private final CsrfTokenRepository csrf;

    public LoginExternoMvcController(LoginExternoController controller, AuthCookieService cookies,
                                     LoginExternoCookie cookiePendente, CsrfTokenRepository csrf) {
        this.controller = controller;
        this.cookies = cookies;
        this.cookiePendente = cookiePendente;
        this.csrf = csrf;
    }

    /** Dados que o Google nao fornece. CPF e celular aceitam mascara; so os digitos seguem adiante. */
    public record FormularioCadastroGoogle(String userName, String nomeCompleto,
                                           @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataNascimento,
                                           SexoEnum sexo, String cpf, String celular) {
        CadastroLoginExternoInDto toDto() {
            return new CadastroLoginExternoInDto(userName, nomeCompleto, dataNascimento, sexo, digitos(cpf), digitos(celular));
        }

        private static String digitos(String valor) {
            return valor == null ? null : valor.replaceAll("\\D", "");
        }
    }

    /** Pagina intermediaria: navegacao iniciada pelo nosso site, para os cookies SameSite=Strict seguirem. */
    @GetMapping("/web/login/google/concluido")
    public String concluido(HttpServletResponse response) {
        semCache(response);
        return "login-google-concluido";
    }

    @GetMapping("/web/cadastro/google")
    public String cadastro(HttpServletRequest request, HttpServletResponse response, Model model) {
        semCache(response);
        try {
            var pendente = controller.consultarCadastro(cookiePendente.ler(request));
            model.addAttribute("email", pendente.email());
            model.addAttribute("form", new FormularioCadastroGoogle(null, pendente.nome(), null, null, null, null));
            return "cadastro-google";
        } catch (LoginExternoPendenteInvalidoException e) {
            return EXPIRADO;
        }
    }

    @PostMapping("/web/cadastro/google")
    public String concluirCadastro(@ModelAttribute("form") FormularioCadastroGoogle form, BindingResult binding,
                                   HttpServletRequest request, HttpServletResponse response, Model model) {
        semCache(response);
        String token = cookiePendente.ler(request);
        try {
            entrar(controller.concluirCadastro(token, form.toDto()), request, response);
            return LOJA;
        } catch (LoginExternoPendenteInvalidoException e) {
            return EXPIRADO;
        } catch (ValidacaoException e) {
            model.addAttribute("erros", e.getErros().values());
        } catch (UniqueKeyDuplicatedException e) {
            model.addAttribute("erro", e.getMessage());
        }
        try {
            model.addAttribute("email", controller.consultarCadastro(token).email());
        } catch (LoginExternoPendenteInvalidoException e) {
            return EXPIRADO;
        }
        return "cadastro-google";
    }

    @GetMapping("/web/login/google/vincular")
    public String vincular(HttpServletRequest request, HttpServletResponse response, Model model) {
        semCache(response);
        try {
            model.addAttribute("email", controller.consultarVinculo(cookiePendente.ler(request)).email());
            return "login-google-vincular";
        } catch (LoginExternoPendenteInvalidoException e) {
            return EXPIRADO;
        }
    }

    @PostMapping("/web/login/google/vincular")
    public String confirmarVinculo(@RequestParam(required = false) String senha, HttpServletRequest request,
                                   HttpServletResponse response, Model model) {
        semCache(response);
        String token = cookiePendente.ler(request);
        try {
            entrar(controller.confirmarVinculo(token, senha), request, response);
            return LOJA;
        } catch (LoginExternoPendenteInvalidoException e) {
            return EXPIRADO;
        } catch (CredenciaisInvalidasException e) {
            model.addAttribute("erro", "Senha incorreta. Tente de novo.");
        }
        try {
            model.addAttribute("email", controller.consultarVinculo(token).email());
        } catch (LoginExternoPendenteInvalidoException e) {
            return EXPIRADO;
        }
        return "login-google-vincular";
    }

    private void entrar(AuthResponse auth, HttpServletRequest request, HttpServletResponse response) {
        cookies.emitir(auth, response);
        cookiePendente.limpar(response);
        // Novo token CSRF depois do login, como no /web/auth/login.
        csrf.saveToken(null, request, response);
    }

    private static void semCache(HttpServletResponse response) {
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
    }
}
