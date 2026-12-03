package br.com.fiap.rei_dos_piratas.infrastructure.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.oauth2.client.web.AuthorizationRequestRepository;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.util.Base64;
import java.util.Map;
import java.util.Set;

/**
 * Guarda o pedido de autorizacao do OAuth2 (state, nonce, code_verifier do PKCE) num cookie assinado com HMAC,
 * em vez da HttpSession: a aplicacao continua sem sessao em memoria e funciona com varias instancias
 * sem afinidade no load balancer.
 * <p>
 * O cookie vale 5 minutos, so e enviado ao callback e usa SameSite=Lax, porque a volta do Google e uma navegacao
 * vinda de outro site. A assinatura impede que o conteudo seja forjado; o state continua sendo conferido pelo Spring.
 */
@Slf4j
public class CookieOAuth2AuthorizationRequestRepository implements AuthorizationRequestRepository<OAuth2AuthorizationRequest> {
    public static final String COOKIE = "oauth2_autorizacao";
    static final String CAMINHO = "/login/oauth2/code/";
    static final Duration VALIDADE = Duration.ofMinutes(5);
    private static final String ALGORITMO = "HmacSHA256";

    private final byte[] chave;
    private final boolean secure;
    private final Clock clock;
    private final ObjectMapper json = new ObjectMapper();

    record Dados(String authorizationUri, String clientId, String redirectUri, Set<String> scopes, String state,
                 Map<String, Object> additionalParameters, Map<String, Object> attributes,
                 String authorizationRequestUri, long expiraEm) {
    }

    public CookieOAuth2AuthorizationRequestRepository(byte[] chave, boolean secure, Clock clock) {
        this.chave = chave.clone();
        this.secure = secure;
        this.clock = clock;
    }

    @Override
    public OAuth2AuthorizationRequest loadAuthorizationRequest(HttpServletRequest request) {
        String valor = AuthCookieService.ler(request, COOKIE);
        if (valor == null) return null;
        try {
            int ponto = valor.indexOf('.');
            if (ponto <= 0) return null;
            String conteudo = valor.substring(0, ponto);
            byte[] assinatura = Base64.getUrlDecoder().decode(valor.substring(ponto + 1));
            if (!MessageDigest.isEqual(assinar(conteudo), assinatura)) {
                log.warn("[OAUTH2] Pedido de autorizacao com assinatura invalida - descartado");
                return null;
            }
            Dados dados = json.readValue(Base64.getUrlDecoder().decode(conteudo), Dados.class);
            if (clock.millis() >= dados.expiraEm()) {
                log.info("[OAUTH2] Pedido de autorizacao expirado - descartado");
                return null;
            }
            return OAuth2AuthorizationRequest.authorizationCode()
                    .authorizationUri(dados.authorizationUri())
                    .clientId(dados.clientId())
                    .redirectUri(dados.redirectUri())
                    .scopes(dados.scopes())
                    .state(dados.state())
                    .additionalParameters(dados.additionalParameters())
                    .attributes(dados.attributes())
                    .authorizationRequestUri(dados.authorizationRequestUri())
                    .build();
        } catch (Exception e) {
            log.warn("[OAUTH2] Pedido de autorizacao ilegivel - descartado ({})", e.getClass().getSimpleName());
            return null;
        }
    }

    @Override
    public void saveAuthorizationRequest(OAuth2AuthorizationRequest pedido, HttpServletRequest request,
                                         HttpServletResponse response) {
        if (pedido == null) {
            apagar(response);
            return;
        }
        Dados dados = new Dados(pedido.getAuthorizationUri(), pedido.getClientId(), pedido.getRedirectUri(),
                pedido.getScopes(), pedido.getState(), pedido.getAdditionalParameters(), pedido.getAttributes(),
                pedido.getAuthorizationRequestUri(), clock.instant().plus(VALIDADE).toEpochMilli());
        try {
            String conteudo = Base64.getUrlEncoder().withoutPadding().encodeToString(json.writeValueAsBytes(dados));
            String assinatura = Base64.getUrlEncoder().withoutPadding().encodeToString(assinar(conteudo));
            escrever(response, conteudo + "." + assinatura, VALIDADE);
        } catch (Exception e) {
            throw new IllegalStateException("Nao foi possivel gravar o pedido de autorizacao", e);
        }
    }

    @Override
    public OAuth2AuthorizationRequest removeAuthorizationRequest(HttpServletRequest request, HttpServletResponse response) {
        OAuth2AuthorizationRequest pedido = loadAuthorizationRequest(request);
        apagar(response);
        return pedido;
    }

    private byte[] assinar(String conteudo) throws GeneralSecurityException {
        Mac mac = Mac.getInstance(ALGORITMO);
        mac.init(new SecretKeySpec(chave, ALGORITMO));
        return mac.doFinal(conteudo.getBytes(StandardCharsets.US_ASCII));
    }

    private void apagar(HttpServletResponse response) {
        escrever(response, "", Duration.ZERO);
    }

    private void escrever(HttpServletResponse response, String valor, Duration prazo) {
        response.addHeader(HttpHeaders.SET_COOKIE, ResponseCookie.from(COOKIE, valor).path(CAMINHO)
                .httpOnly(true).secure(secure).sameSite("Lax").maxAge(prazo).build().toString());
    }
}
