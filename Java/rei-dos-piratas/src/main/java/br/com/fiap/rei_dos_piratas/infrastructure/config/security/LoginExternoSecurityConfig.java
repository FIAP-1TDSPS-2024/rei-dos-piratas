package br.com.fiap.rei_dos_piratas.infrastructure.config.security;

import br.com.fiap.rei_dos_piratas.infrastructure.security.AuthCookieService;
import br.com.fiap.rei_dos_piratas.infrastructure.security.CookieOAuth2AuthorizationRequestRepository;
import br.com.fiap.rei_dos_piratas.infrastructure.security.LoginExternoCookie;
import br.com.fiap.rei_dos_piratas.infrastructure.security.LoginExternoSucessoHandler;
import br.com.fiap.rei_dos_piratas.interfaces.controller.LoginExternoController;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.DefaultOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestCustomizers;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizedClientRepository;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.time.Clock;

/** Pecas do login com Google (oauth2Login) usadas pelo SecurityConfig. */
@Configuration
@Slf4j
public class LoginExternoSecurityConfig {
    static final String URI_AUTORIZACAO = "/oauth2/authorization";

    @Bean
    public LoginExternoCookie loginExternoCookie(@Value("${app.auth.cookie-secure:true}") boolean secure, Clock clock) {
        return new LoginExternoCookie(secure, clock);
    }

    /**
     * Chave do cookie do pedido de autorizacao derivada do JWT_SECRET com um rotulo proprio (HMAC):
     * nao exige outra variavel de ambiente e nao reaproveita a mesma chave em dois usos.
     */
    @Bean
    public CookieOAuth2AuthorizationRequestRepository oauth2AuthorizationRequestRepository(
            @Value("${jwt.secret}") String segredoJwt, @Value("${app.auth.cookie-secure:true}") boolean secure,
            Clock clock) throws GeneralSecurityException {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(segredoJwt.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        byte[] chave = mac.doFinal("oauth2-pedido-autorizacao".getBytes(StandardCharsets.UTF_8));
        return new CookieOAuth2AuthorizationRequestRepository(chave, secure, clock);
    }

    /** PKCE (S256) alem do client secret; o nonce do OIDC ja e incluido pelo Spring. */
    @Bean
    public OAuth2AuthorizationRequestResolver oauth2AuthorizationRequestResolver(ClientRegistrationRepository registros) {
        var resolver = new DefaultOAuth2AuthorizationRequestResolver(registros, URI_AUTORIZACAO);
        resolver.setAuthorizationRequestCustomizer(OAuth2AuthorizationRequestCustomizers.withPkce());
        return resolver;
    }

    /** Nao guardamos os tokens do Google: so a identidade importa, e a sessao e a nossa (JWT). */
    @Bean
    public OAuth2AuthorizedClientRepository semGuardaDeClienteAutorizado() {
        return new OAuth2AuthorizedClientRepository() {
            @Override
            public <T extends OAuth2AuthorizedClient> T loadAuthorizedClient(String registrationId,
                    Authentication principal, HttpServletRequest request) {
                return null;
            }

            @Override
            public void saveAuthorizedClient(OAuth2AuthorizedClient client, Authentication principal,
                                             HttpServletRequest request, HttpServletResponse response) {
                // Descartado de proposito.
            }

            @Override
            public void removeAuthorizedClient(String registrationId, Authentication principal,
                                               HttpServletRequest request, HttpServletResponse response) {
                // Nada guardado.
            }
        };
    }

    @Bean
    public LoginExternoSucessoHandler loginExternoSucessoHandler(LoginExternoController controller,
                                                                 AuthCookieService cookies,
                                                                 LoginExternoCookie cookiePendente) {
        return new LoginExternoSucessoHandler(controller, cookies, cookiePendente);
    }

    /** state invalido, codigo recusado, ID token invalido: volta ao login (so o codigo do erro no log). */
    @Bean
    public AuthenticationFailureHandler loginExternoFalhaHandler() {
        return (request, response, excecao) -> {
            String codigo = excecao instanceof OAuth2AuthenticationException oauth2
                    ? oauth2.getError().getErrorCode() : excecao.getClass().getSimpleName();
            log.warn("[LOGIN-EXTERNO] Retorno do Google recusado - erro={}", codigo);
            response.sendRedirect("/web/login?google=falha");
        };
    }
}
