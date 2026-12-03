package br.com.fiap.rei_dos_piratas.infrastructure.security;

import br.com.fiap.rei_dos_piratas.domain.Enum.EtapaLoginExterno;
import br.com.fiap.rei_dos_piratas.domain.Enum.ProvedorIdentidade;
import br.com.fiap.rei_dos_piratas.domain.exceptions.CredenciaisInvalidasException;
import br.com.fiap.rei_dos_piratas.interfaces.controller.LoginExternoController;
import br.com.fiap.rei_dos_piratas.interfaces.dto.usuarios.IdentidadeExternaInDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.usuarios.LoginExternoOutDto;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;

import java.io.IOException;

/**
 * Fim do oauth2Login: o Spring ja validou state, nonce, PKCE e o ID token do Google.
 * Converte o usuario OIDC na identidade de dominio e troca a autenticacao do Spring pelos nossos cookies
 * (JWT + refresh) ou pelo cookie do login pendente. Nada do Google fica guardado.
 */
@Slf4j
public class LoginExternoSucessoHandler implements AuthenticationSuccessHandler {
    static final String CONCLUIDO = "/web/login/google/concluido";
    static final String CADASTRO = "/web/cadastro/google";
    static final String VINCULO = "/web/login/google/vincular";
    static final String RECUSADO = "/web/login?google=recusado";
    static final String FALHA = "/web/login?google=falha";

    private final LoginExternoController controller;
    private final AuthCookieService cookies;
    private final LoginExternoCookie cookiePendente;

    public LoginExternoSucessoHandler(LoginExternoController controller, AuthCookieService cookies,
                                      LoginExternoCookie cookiePendente) {
        this.controller = controller;
        this.cookies = cookies;
        this.cookiePendente = cookiePendente;
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
                                        Authentication authentication) throws IOException {
        // A sessao e nossa (JWT); a autenticacao do Spring nao segue adiante.
        SecurityContextHolder.clearContext();

        if (!(authentication instanceof OAuth2AuthenticationToken token)
                || !"google".equals(token.getAuthorizedClientRegistrationId())
                || !(token.getPrincipal() instanceof OidcUser usuario)) {
            log.warn("[LOGIN-EXTERNO] Autenticacao externa nao suportada - descartada");
            response.sendRedirect(FALHA);
            return;
        }

        var identidade = new IdentidadeExternaInDto(ProvedorIdentidade.GOOGLE, usuario.getSubject(),
                usuario.getEmail(), Boolean.TRUE.equals(usuario.getEmailVerified()), usuario.getFullName());
        LoginExternoOutDto resultado;
        try {
            resultado = controller.entrar(identidade);
        } catch (CredenciaisInvalidasException e) {
            response.sendRedirect(RECUSADO);
            return;
        }

        if (resultado.autenticado()) {
            cookies.emitir(resultado.auth(), response);
            // Pagina intermediaria: os cookies SameSite=Strict nao seguem num redirect vindo do Google.
            response.sendRedirect(CONCLUIDO);
            return;
        }
        cookiePendente.gravar(response, resultado.tokenPendente(), resultado.pendenteExpiraEm());
        response.sendRedirect(resultado.etapa() == EtapaLoginExterno.COMPLETAR_CADASTRO ? CADASTRO : VINCULO);
    }
}
