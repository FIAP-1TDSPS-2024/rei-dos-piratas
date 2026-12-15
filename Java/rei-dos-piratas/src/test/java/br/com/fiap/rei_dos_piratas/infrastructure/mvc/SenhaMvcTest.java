package br.com.fiap.rei_dos_piratas.infrastructure.mvc;

import br.com.fiap.rei_dos_piratas.domain.exceptions.TokenInvalidoException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.ValidacaoException;
import br.com.fiap.rei_dos_piratas.infrastructure.security.AuthCookieService;
import br.com.fiap.rei_dos_piratas.interfaces.controller.AuthController;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Telas do "esqueci minha senha" (templates reais). Permissoes no PermissoesIntegrationTest. */
@WebMvcTest({SenhaMvcController.class, LoginMvcController.class})
@AutoConfigureMockMvc(addFilters = false)
class SenhaMvcTest {

    private static final String TOKEN = "segredo-do-link-abc123";

    @Autowired MockMvc mvc;
    @MockBean AuthController auth;
    @MockBean AuthCookieService cookies;
    @MockBean CsrfTokenRepository csrf;

    // ---- pedido do link ----

    @Test
    void esqueciMostraOFormularioDoEmail() throws Exception {
        mvc.perform(get("/web/senha/esqueci"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("action=\"/web/senha/esqueci\"")))
                .andExpect(content().string(containsString("name=\"email\"")));
    }

    @Test
    void pedidoDoLinkChamaOServicoERedirecionaComAMesmaResposta() throws Exception {
        mvc.perform(post("/web/senha/esqueci").param("email", "cliente@email.test"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/web/senha/esqueci?enviado"));

        verify(auth).solicitarRedefinicaoSenha("cliente@email.test");
    }

    @Test
    void depoisDoPedidoNaoRevelaSeAContaExiste() throws Exception {
        mvc.perform(get("/web/senha/esqueci").param("enviado", ""))
                .andExpect(content().string(containsString("Se houver uma conta com esse e-mail")));
    }

    // ---- link do e-mail ----

    @Test
    void linkValidoMostraOFormularioDaSenhaNovaComOTokenOculto() throws Exception {
        when(auth.linkRedefinicaoSenhaValido(TOKEN)).thenReturn(true);

        mvc.perform(get("/web/senha/redefinir").param("token", TOKEN))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("action=\"/web/senha/redefinir\"")))
                .andExpect(content().string(containsString("type=\"hidden\" name=\"token\" value=\"" + TOKEN + "\"")))
                .andExpect(content().string(containsString("name=\"senha\"")))
                .andExpect(content().string(containsString("name=\"confirmacao\"")));
    }

    @Test
    void oTokenSoApareceNoCampoOculto() throws Exception {
        when(auth.linkRedefinicaoSenhaValido(TOKEN)).thenReturn(true);

        String html = mvc.perform(get("/web/senha/redefinir").param("token", TOKEN))
                .andReturn().getResponse().getContentAsString();

        assertThat(html.split(TOKEN, -1)).hasSize(2);
    }

    /** O token esta na URL: same-origin nao manda o Referer ao CDN e mantem o Origin do POST do formulario. */
    @Test
    void paginaDoLinkNaoVazaOTokenPeloRefererNemFicaEmCache() throws Exception {
        when(auth.linkRedefinicaoSenhaValido(TOKEN)).thenReturn(true);

        mvc.perform(get("/web/senha/redefinir").param("token", TOKEN))
                .andExpect(header().string("Referrer-Policy", "same-origin"))
                .andExpect(header().string("Cache-Control", containsString("no-store")))
                .andExpect(content().string(not(containsString("no-referrer"))));
    }

    @Test
    void linkInvalidoOuExpiradoOfereceNovoLinkSemFormularioNemToken() throws Exception {
        when(auth.linkRedefinicaoSenhaValido("vencido")).thenReturn(false);

        mvc.perform(get("/web/senha/redefinir").param("token", "vencido"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("O link é inválido ou expirou")))
                .andExpect(content().string(containsString("href=\"/web/senha/esqueci\"")))
                .andExpect(content().string(not(containsString("name=\"senha\""))))
                .andExpect(content().string(not(containsString("vencido"))));
    }

    @Test
    void linkSemTokenEInvalido() throws Exception {
        mvc.perform(get("/web/senha/redefinir"))
                .andExpect(content().string(containsString("O link é inválido ou expirou")));

        verify(auth, never()).linkRedefinicaoSenhaValido(any());
    }

    // ---- senha nova ----

    @Test
    void senhaNovaERedefinidaELevaAoLogin() throws Exception {
        mvc.perform(post("/web/senha/redefinir")
                        .param("token", TOKEN).param("senha", "NovaSenha123").param("confirmacao", "NovaSenha123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/web/login?senhaRedefinida"));

        verify(auth).redefinirSenha(TOKEN, "NovaSenha123");
    }

    @Test
    void senhasDiferentesNaoTrocamASenha() throws Exception {
        mvc.perform(post("/web/senha/redefinir")
                        .param("token", TOKEN).param("senha", "NovaSenha123").param("confirmacao", "OutraSenha123"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("As senhas não conferem")))
                .andExpect(content().string(containsString("type=\"hidden\" name=\"token\" value=\"" + TOKEN + "\"")));

        verify(auth, never()).redefinirSenha(any(), any());
    }

    @Test
    void senhaForaDaRegraMostraAMensagemSemRepetirASenha() throws Exception {
        doThrow(new ValidacaoException(Map.of("senha", "A senha deve possuir de 8 a 20 caracteres")))
                .when(auth).redefinirSenha(TOKEN, "Curta12");

        mvc.perform(post("/web/senha/redefinir")
                        .param("token", TOKEN).param("senha", "Curta12").param("confirmacao", "Curta12"))
                .andExpect(status().isOk())
                .andExpect(header().string("Referrer-Policy", "same-origin"))
                .andExpect(content().string(containsString("A senha deve possuir de 8 a 20 caracteres")))
                .andExpect(content().string(containsString("type=\"hidden\" name=\"token\" value=\"" + TOKEN + "\"")))
                .andExpect(content().string(not(containsString("Curta12"))));
    }

    @Test
    void linkQueVenceuAntesDoEnvioOfereceNovoLink() throws Exception {
        doThrow(new TokenInvalidoException()).when(auth).redefinirSenha(any(), any());

        mvc.perform(post("/web/senha/redefinir")
                        .param("token", TOKEN).param("senha", "NovaSenha123").param("confirmacao", "NovaSenha123"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("O link é inválido ou expirou")))
                .andExpect(content().string(not(containsString(TOKEN))));
    }

    // ---- login ----

    @Test
    void loginAvisaQueASenhaFoiRedefinida() throws Exception {
        mvc.perform(get("/web/login").param("senhaRedefinida", ""))
                .andExpect(content().string(containsString("Senha alterada! Entre com a nova senha.")));
    }

    @Test
    void loginOfereceOEsqueciMinhaSenha() throws Exception {
        mvc.perform(get("/web/login"))
                .andExpect(content().string(containsString("href=\"/web/senha/esqueci\"")))
                .andExpect(content().string(containsString("Esqueci minha senha")));
    }
}
