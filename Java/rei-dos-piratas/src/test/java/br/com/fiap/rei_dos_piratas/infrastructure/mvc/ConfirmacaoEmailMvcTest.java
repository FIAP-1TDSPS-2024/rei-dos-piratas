package br.com.fiap.rei_dos_piratas.infrastructure.mvc;

import br.com.fiap.rei_dos_piratas.domain.exceptions.TokenInvalidoException;
import br.com.fiap.rei_dos_piratas.infrastructure.security.AuthCookieService;
import br.com.fiap.rei_dos_piratas.interfaces.controller.AuthController;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Telas da confirmacao de e-mail do cadastro (templates reais). Permissoes no PermissoesIntegrationTest. */
@WebMvcTest(LoginMvcController.class)
@AutoConfigureMockMvc(addFilters = false)
class ConfirmacaoEmailMvcTest {

    @Autowired MockMvc mvc;
    @MockBean AuthController auth;
    @MockBean AuthCookieService cookies;
    @MockBean CsrfTokenRepository csrf;

    // ---- link do e-mail ----

    @Test
    void linkValidoConfirmaERedirecionaAoLogin() throws Exception {
        mvc.perform(get("/web/cadastro/confirmar").param("token", "segredo-do-link"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/web/login?confirmado"));

        verify(auth).confirmarEmail("segredo-do-link");
    }

    @Test
    void linkInvalidoOuExpiradoLevaAoPedidoDeNovoLinkSemOToken() throws Exception {
        doThrow(new TokenInvalidoException()).when(auth).confirmarEmail("vencido");

        mvc.perform(get("/web/cadastro/confirmar").param("token", "vencido"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/web/cadastro/confirmacao?link=invalido"));
    }

    @Test
    void linkSemTokenLevaAoPedidoDeNovoLink() throws Exception {
        mvc.perform(get("/web/cadastro/confirmar"))
                .andExpect(redirectedUrl("/web/cadastro/confirmacao?link=invalido"));

        verify(auth, never()).confirmarEmail(any());
    }

    // ---- pagina de confirmacao ----

    @Test
    void depoisDoCadastroAvisaQueOLinkFoiEnviadoEOfereceReenvio() throws Exception {
        mvc.perform(get("/web/cadastro/confirmacao").param("enviado", ""))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Enviamos um link de confirmação")))
                .andExpect(content().string(containsString("action=\"/web/cadastro/confirmacao/reenviar\"")))
                .andExpect(content().string(containsString("name=\"email\"")));
    }

    @Test
    void linkInvalidoExplicaEOfereceReenvio() throws Exception {
        mvc.perform(get("/web/cadastro/confirmacao").param("link", "invalido"))
                .andExpect(content().string(containsString("O link é inválido ou expirou")))
                .andExpect(content().string(containsString("action=\"/web/cadastro/confirmacao/reenviar\"")));
    }

    /** Com "no-referrer" o navegador manda Origin: null no POST do formulario e o CORS recusa o reenvio. */
    @Test
    void paginaNaoUsaPoliticaNoReferrerQueAnulaOOriginDoFormulario() throws Exception {
        mvc.perform(get("/web/cadastro/confirmacao").param("link", "invalido"))
                .andExpect(content().string(not(containsString("no-referrer"))));
    }

    @Test
    void depoisDoReenvioNaoRevelaSeAContaExiste() throws Exception {
        mvc.perform(get("/web/cadastro/confirmacao").param("reenviado", ""))
                .andExpect(content().string(containsString("Se houver um cadastro aguardando confirmação")))
                .andExpect(content().string(not(containsString("O link é inválido"))));
    }

    @Test
    void reenvioPeloFormularioRedirecionaComAMesmaResposta() throws Exception {
        mvc.perform(post("/web/cadastro/confirmacao/reenviar").param("email", "cliente@email.test"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/web/cadastro/confirmacao?reenviado"));

        verify(auth).reenviarConfirmacao("cliente@email.test");
    }

    // ---- login e cadastro ----

    @Test
    void loginAvisaQueOEmailFoiConfirmado() throws Exception {
        mvc.perform(get("/web/login").param("confirmado", ""))
                .andExpect(content().string(containsString("E-mail confirmado")));
    }

    @Test
    void loginOrientaQuemAindaNaoConfirmouOEmail() throws Exception {
        mvc.perform(get("/web/login"))
                .andExpect(content().string(containsString("emailNaoConfirmado")))
                .andExpect(content().string(containsString("/web/cadastro/confirmacao")));
    }

    @Test
    void cadastroLevaAPaginaDeConfirmacaoEmVezDaLoja() throws Exception {
        mvc.perform(get("/web/cadastro"))
                .andExpect(content().string(containsString("/web/cadastro/confirmacao?enviado")));
    }
}
