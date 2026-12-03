package br.com.fiap.rei_dos_piratas.infrastructure.security;

import br.com.fiap.rei_dos_piratas.domain.Enum.EtapaLoginExterno;
import br.com.fiap.rei_dos_piratas.domain.Enum.ProvedorIdentidade;
import br.com.fiap.rei_dos_piratas.domain.exceptions.CredenciaisInvalidasException;
import br.com.fiap.rei_dos_piratas.interfaces.controller.LoginExternoController;
import br.com.fiap.rei_dos_piratas.interfaces.dto.usuarios.AuthResponse;
import br.com.fiap.rei_dos_piratas.interfaces.dto.usuarios.IdentidadeExternaInDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.usuarios.LoginExternoOutDto;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class LoginExternoSucessoHandlerTest {

    private final Instant agora = Instant.parse("2026-12-03T12:00:00Z");
    private final LoginExternoController controller = mock(LoginExternoController.class);
    private final AuthCookieService cookies = mock(AuthCookieService.class);
    private final LoginExternoCookie cookiePendente = new LoginExternoCookie(true, Clock.fixed(agora, ZoneOffset.UTC));
    private final LoginExternoSucessoHandler handler = new LoginExternoSucessoHandler(controller, cookies, cookiePendente);

    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final MockHttpServletResponse response = new MockHttpServletResponse();

    @AfterEach
    void limparContexto() {
        SecurityContextHolder.clearContext();
    }

    private OAuth2AuthenticationToken loginGoogle(boolean emailVerificado) {
        OidcIdToken idToken = OidcIdToken.withTokenValue("id-token-secreto")
                .subject("sub-1").claim("email", "luffy@gmail.com").claim("email_verified", emailVerificado)
                .claim("name", "Monkey D. Luffy").issuedAt(agora).expiresAt(agora.plusSeconds(3600)).build();
        var usuario = new DefaultOidcUser(AuthorityUtils.createAuthorityList("OIDC_USER"), idToken);
        return new OAuth2AuthenticationToken(usuario, usuario.getAuthorities(), "google");
    }

    @Test
    void repassaAIdentidadeDoGoogleAoController() throws Exception {
        when(controller.entrar(any())).thenReturn(
                new LoginExternoOutDto(null, EtapaLoginExterno.COMPLETAR_CADASTRO, "tok", agora.plusSeconds(1800)));

        handler.onAuthenticationSuccess(request, response, loginGoogle(false));

        verify(controller).entrar(new IdentidadeExternaInDto(ProvedorIdentidade.GOOGLE, "sub-1", "luffy@gmail.com",
                false, "Monkey D. Luffy"));
    }

    @Test
    void autenticadoGravaOsCookiesDeSessaoEVaiParaAPaginaDeConclusao() throws Exception {
        SecurityContextHolder.getContext().setAuthentication(loginGoogle(true));
        var auth = new AuthResponse("jwt", null, null, List.of(), "refresh", agora.plusSeconds(600));
        when(controller.entrar(any())).thenReturn(new LoginExternoOutDto(auth, null, null, null));

        handler.onAuthenticationSuccess(request, response, loginGoogle(true));

        verify(cookies).emitir(auth, response);
        assertThat(response.getRedirectedUrl()).isEqualTo("/web/login/google/concluido");
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void cadastroPendenteGuardaOTokenEmCookieEVaiParaOFormulario() throws Exception {
        when(controller.entrar(any())).thenReturn(
                new LoginExternoOutDto(null, EtapaLoginExterno.COMPLETAR_CADASTRO, "token-opaco", agora.plusSeconds(1800)));

        handler.onAuthenticationSuccess(request, response, loginGoogle(true));

        assertThat(response.getRedirectedUrl()).isEqualTo("/web/cadastro/google");
        assertThat(response.getHeader("Set-Cookie")).startsWith(LoginExternoCookie.NOME + "=token-opaco")
                .contains("Path=/web", "HttpOnly", "Secure", "SameSite=Lax", "Max-Age=1800");
        verifyNoInteractions(cookies);
    }

    @Test
    void vinculoPendenteVaiParaAConfirmacaoDaSenha() throws Exception {
        when(controller.entrar(any())).thenReturn(
                new LoginExternoOutDto(null, EtapaLoginExterno.CONFIRMAR_VINCULO, "token-opaco", agora.plusSeconds(1800)));

        handler.onAuthenticationSuccess(request, response, loginGoogle(true));

        assertThat(response.getRedirectedUrl()).isEqualTo("/web/login/google/vincular");
    }

    @Test
    void loginRecusadoVoltaParaOLoginSemCookies() throws Exception {
        when(controller.entrar(any())).thenThrow(new CredenciaisInvalidasException());

        handler.onAuthenticationSuccess(request, response, loginGoogle(false));

        assertThat(response.getRedirectedUrl()).isEqualTo("/web/login?google=recusado");
        assertThat(response.getHeader("Set-Cookie")).isNull();
        verifyNoInteractions(cookies);
    }

    @Test
    void provedorDesconhecidoVoltaParaOLogin() throws Exception {
        var outro = new OAuth2AuthenticationToken(loginGoogle(true).getPrincipal(),
                AuthorityUtils.createAuthorityList("OIDC_USER"), "github");

        handler.onAuthenticationSuccess(request, response, outro);

        assertThat(response.getRedirectedUrl()).isEqualTo("/web/login?google=falha");
        verifyNoInteractions(controller);
    }
}
