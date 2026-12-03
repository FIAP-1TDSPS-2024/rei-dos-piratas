package br.com.fiap.rei_dos_piratas.infrastructure.security;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class CookieOAuth2AuthorizationRequestRepositoryTest {

    private final byte[] chave = "chave-de-teste-com-32-bytes-ou-mais!!".getBytes(StandardCharsets.UTF_8);
    private final Instant agora = Instant.parse("2026-12-03T12:00:00Z");

    private CookieOAuth2AuthorizationRequestRepository repositorio(Instant instante) {
        return new CookieOAuth2AuthorizationRequestRepository(chave, true, Clock.fixed(instante, ZoneOffset.UTC));
    }

    private OAuth2AuthorizationRequest pedido() {
        return OAuth2AuthorizationRequest.authorizationCode()
                .authorizationUri("https://accounts.google.com/o/oauth2/v2/auth")
                .clientId("client-id-teste")
                .redirectUri("https://loja.example/login/oauth2/code/google")
                .scopes(Set.of("openid", "email", "profile"))
                .state("estado-123")
                .additionalParameters(Map.of("nonce", "hash-do-nonce", "code_challenge", "desafio",
                        "code_challenge_method", "S256"))
                .attributes(Map.of("registration_id", "google", "nonce", "nonce-123", "code_verifier", "verificador"))
                .build();
    }

    private MockHttpServletRequest requisicaoCom(MockHttpServletResponse resposta) {
        MockHttpServletRequest requisicao = new MockHttpServletRequest();
        requisicao.setCookies(resposta.getCookie(CookieOAuth2AuthorizationRequestRepository.COOKIE));
        return requisicao;
    }

    private MockHttpServletResponse salvar(OAuth2AuthorizationRequest pedido) {
        MockHttpServletResponse resposta = new MockHttpServletResponse();
        repositorio(agora).saveAuthorizationRequest(pedido, new MockHttpServletRequest(), resposta);
        return resposta;
    }

    @Test
    void deveCarregarOMesmoPedidoQueFoiSalvo() {
        OAuth2AuthorizationRequest original = pedido();
        MockHttpServletResponse resposta = salvar(original);

        OAuth2AuthorizationRequest lido = repositorio(agora.plusSeconds(60)).loadAuthorizationRequest(requisicaoCom(resposta));

        assertThat(lido).isNotNull();
        assertThat(lido.getState()).isEqualTo("estado-123");
        assertThat(lido.getClientId()).isEqualTo(original.getClientId());
        assertThat(lido.getRedirectUri()).isEqualTo(original.getRedirectUri());
        assertThat(lido.getAuthorizationUri()).isEqualTo(original.getAuthorizationUri());
        assertThat(lido.getScopes()).isEqualTo(original.getScopes());
        assertThat(lido.getAttributes()).isEqualTo(original.getAttributes());
        assertThat(lido.getAdditionalParameters()).isEqualTo(original.getAdditionalParameters());
        assertThat(lido.getAuthorizationRequestUri()).isEqualTo(original.getAuthorizationRequestUri());
    }

    @Test
    void cookieEHttpOnlySecureLaxSoNoCallbackEComPrazoCurto() {
        String setCookie = salvar(pedido()).getHeader("Set-Cookie");

        assertThat(setCookie).startsWith(CookieOAuth2AuthorizationRequestRepository.COOKIE + "=")
                .contains("Path=/login/oauth2/code/", "HttpOnly", "Secure", "SameSite=Lax", "Max-Age=300");
    }

    @Test
    void cookieAdulteradoEIgnorado() {
        Cookie cookie = salvar(pedido()).getCookie(CookieOAuth2AuthorizationRequestRepository.COOKIE);
        String valor = cookie.getValue();
        char trocado = valor.charAt(3) == 'A' ? 'B' : 'A';
        MockHttpServletRequest requisicao = new MockHttpServletRequest();
        requisicao.setCookies(new Cookie(cookie.getName(), valor.substring(0, 3) + trocado + valor.substring(4)));

        assertThat(repositorio(agora).loadAuthorizationRequest(requisicao)).isNull();
    }

    @Test
    void cookieAssinadoComOutraChaveEIgnorado() {
        MockHttpServletResponse resposta = salvar(pedido());
        var outraChave = new CookieOAuth2AuthorizationRequestRepository(
                "outra-chave-de-teste-com-32-bytes!!!".getBytes(StandardCharsets.UTF_8), true,
                Clock.fixed(agora, ZoneOffset.UTC));

        assertThat(outraChave.loadAuthorizationRequest(requisicaoCom(resposta))).isNull();
    }

    @Test
    void cookieExpiradoEIgnorado() {
        MockHttpServletResponse resposta = salvar(pedido());

        assertThat(repositorio(agora.plus(Duration.ofMinutes(5))).loadAuthorizationRequest(requisicaoCom(resposta)))
                .isNull();
    }

    @Test
    void cookieComLixoEIgnoradoSemErro() {
        MockHttpServletRequest requisicao = new MockHttpServletRequest();
        requisicao.setCookies(new Cookie(CookieOAuth2AuthorizationRequestRepository.COOKIE, "lixo.sem-formato"));

        assertThat(repositorio(agora).loadAuthorizationRequest(requisicao)).isNull();
        assertThat(repositorio(agora).loadAuthorizationRequest(new MockHttpServletRequest())).isNull();
    }

    @Test
    void removerDevolveOPedidoEApagaOCookie() {
        MockHttpServletResponse salvo = salvar(pedido());
        MockHttpServletResponse resposta = new MockHttpServletResponse();

        OAuth2AuthorizationRequest removido = repositorio(agora).removeAuthorizationRequest(requisicaoCom(salvo), resposta);

        assertThat(removido.getState()).isEqualTo("estado-123");
        assertThat(resposta.getHeader("Set-Cookie")).contains("Max-Age=0", "Path=/login/oauth2/code/");
    }

    @Test
    void salvarNuloApagaOCookie() {
        MockHttpServletResponse resposta = new MockHttpServletResponse();

        repositorio(agora).saveAuthorizationRequest(null, new MockHttpServletRequest(), resposta);

        assertThat(resposta.getHeader("Set-Cookie")).contains("Max-Age=0");
    }
}
