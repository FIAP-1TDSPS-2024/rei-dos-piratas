package br.com.fiap.rei_dos_piratas.infrastructure.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/**
 * Token opaco do login com Google ainda pendente (cadastro ou confirmacao do vinculo).
 * SameSite=Lax porque e gravado na volta do Google (navegacao vinda de outro site) e lido logo em seguida.
 */
public class LoginExternoCookie {
    public static final String NOME = "login_externo";
    private static final String CAMINHO = "/web";

    private final boolean secure;
    private final Clock clock;

    public LoginExternoCookie(boolean secure, Clock clock) {
        this.secure = secure;
        this.clock = clock;
    }

    public void gravar(HttpServletResponse response, String token, Instant expiraEm) {
        Duration prazo = Duration.between(clock.instant(), expiraEm);
        escrever(response, token, prazo.isNegative() ? Duration.ZERO : prazo);
    }

    public String ler(HttpServletRequest request) {
        return AuthCookieService.ler(request, NOME);
    }

    public void limpar(HttpServletResponse response) {
        escrever(response, "", Duration.ZERO);
    }

    private void escrever(HttpServletResponse response, String valor, Duration prazo) {
        response.addHeader(HttpHeaders.SET_COOKIE, ResponseCookie.from(NOME, valor).path(CAMINHO)
                .httpOnly(true).secure(secure).sameSite("Lax").maxAge(prazo).build().toString());
    }
}
