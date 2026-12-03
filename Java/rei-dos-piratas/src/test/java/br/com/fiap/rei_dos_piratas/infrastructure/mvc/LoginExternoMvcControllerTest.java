package br.com.fiap.rei_dos_piratas.infrastructure.mvc;

import br.com.fiap.rei_dos_piratas.domain.Enum.SexoEnum;
import br.com.fiap.rei_dos_piratas.domain.exceptions.CredenciaisInvalidasException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.LoginExternoPendenteInvalidoException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.UniqueKeyDuplicatedException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.ValidacaoException;
import br.com.fiap.rei_dos_piratas.infrastructure.security.AuthCookieService;
import br.com.fiap.rei_dos_piratas.infrastructure.security.LoginExternoCookie;
import br.com.fiap.rei_dos_piratas.interfaces.controller.AuthController;
import br.com.fiap.rei_dos_piratas.interfaces.controller.LoginExternoController;
import br.com.fiap.rei_dos_piratas.interfaces.dto.usuarios.AuthResponse;
import br.com.fiap.rei_dos_piratas.interfaces.dto.usuarios.CadastroLoginExternoInDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.usuarios.LoginExternoPendenteOutDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Telas do login com Google (renderiza os templates reais). Permissoes das rotas ficam no PermissoesIntegrationTest.
 */
@WebMvcTest({LoginExternoMvcController.class, LoginMvcController.class})
@AutoConfigureMockMvc(addFilters = false)
class LoginExternoMvcControllerTest {

    @Autowired MockMvc mvc;
    @MockBean LoginExternoController loginExterno;
    @MockBean AuthController auth;
    @MockBean AuthCookieService cookies;
    @MockBean LoginExternoCookie cookiePendente;
    @MockBean CsrfTokenRepository csrf;

    private final AuthResponse sessao = new AuthResponse("jwt", null, null, List.of(), "refresh",
            Instant.parse("2026-12-10T12:00:00Z"));

    @BeforeEach
    void tokenNoCookie() {
        when(cookiePendente.ler(any())).thenReturn("token-opaco");
    }

    // ---- login ----

    @Test
    void telaDeLoginOfereceEntrarComGoogle() throws Exception {
        mvc.perform(get("/web/login"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("href=\"/oauth2/authorization/google\"")));
    }

    @Test
    void telaDeLoginExplicaLoginComGoogleRecusado() throws Exception {
        mvc.perform(get("/web/login").param("google", "recusado"))
                .andExpect(content().string(containsString("Não foi possível entrar com o Google")));
    }

    @Test
    void telaDeLoginExplicaLoginComGoogleExpirado() throws Exception {
        mvc.perform(get("/web/login").param("google", "expirado"))
                .andExpect(content().string(containsString("expirou")));
    }

    // ---- conclusao ----

    @Test
    void paginaDeConclusaoSegueParaALojaSemCache() throws Exception {
        mvc.perform(get("/web/login/google/concluido"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", containsString("no-store")))
                .andExpect(content().string(containsString("url=/web/produtos")));
    }

    // ---- cadastro ----

    @Test
    void formularioDeCadastroVemPreenchidoComOsDadosDoGoogle() throws Exception {
        when(loginExterno.consultarCadastro("token-opaco"))
                .thenReturn(new LoginExternoPendenteOutDto("luffy@gmail.com", "Monkey D. Luffy"));

        mvc.perform(get("/web/cadastro/google"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", containsString("no-store")))
                .andExpect(content().string(containsString("value=\"luffy@gmail.com\"")))
                .andExpect(content().string(containsString("readonly")))
                .andExpect(content().string(containsString("value=\"Monkey D. Luffy\"")))
                .andExpect(content().string(not(containsString("token-opaco"))))
                .andExpect(content().string(not(containsString("name=\"senha\""))));
    }

    @Test
    void formularioDeCadastroSemLoginPendenteVoltaParaOLogin() throws Exception {
        when(loginExterno.consultarCadastro(any())).thenThrow(new LoginExternoPendenteInvalidoException());

        mvc.perform(get("/web/cadastro/google"))
                .andExpect(redirectedUrl("/web/login?google=expirado"));
    }

    @Test
    void formularioDeCadastroSemCookieVoltaParaOLogin() throws Exception {
        when(cookiePendente.ler(any())).thenReturn(null);
        when(loginExterno.consultarCadastro(null)).thenThrow(new LoginExternoPendenteInvalidoException());

        mvc.perform(get("/web/cadastro/google"))
                .andExpect(redirectedUrl("/web/login?google=expirado"));
    }

    @Test
    void cadastroConcluidoGravaOsCookiesEApagaOPendente() throws Exception {
        when(loginExterno.concluirCadastro(eq("token-opaco"), any())).thenReturn(sessao);

        mvc.perform(post("/web/cadastro/google")
                        .param("userName", "luffy_google").param("nomeCompleto", "Monkey D. Luffy")
                        .param("dataNascimento", "2000-05-05").param("sexo", "M")
                        .param("cpf", "529.982.247-25").param("celular", "(11) 99999-9999"))
                .andExpect(redirectedUrl("/web/produtos"));

        verify(loginExterno).concluirCadastro("token-opaco", new CadastroLoginExternoInDto("luffy_google",
                "Monkey D. Luffy", LocalDate.of(2000, 5, 5), SexoEnum.M, "52998224725", "11999999999"));
        verify(cookies).emitir(eq(sessao), any());
        verify(cookiePendente).limpar(any());
    }

    @Test
    void cadastroComDadosInvalidosVoltaAoFormularioComOsErros() throws Exception {
        when(loginExterno.concluirCadastro(any(), any()))
                .thenThrow(new ValidacaoException(Map.of("cpf", "Insira um CPF válido")));
        when(loginExterno.consultarCadastro("token-opaco"))
                .thenReturn(new LoginExternoPendenteOutDto("luffy@gmail.com", "Monkey D. Luffy"));

        mvc.perform(post("/web/cadastro/google")
                        .param("userName", "luffy_google").param("nomeCompleto", "Monkey D. Luffy")
                        .param("dataNascimento", "2000-05-05").param("sexo", "M")
                        .param("cpf", "111").param("celular", "11999999999"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Insira um CPF válido")))
                .andExpect(content().string(containsString("value=\"luffy_google\"")))
                .andExpect(content().string(containsString("value=\"luffy@gmail.com\"")));
        verifyNoInteractions(cookies);
        verify(cookiePendente, never()).limpar(any());
    }

    @Test
    void cadastroComDadoDuplicadoVoltaAoFormularioComAMensagem() throws Exception {
        when(loginExterno.concluirCadastro(any(), any()))
                .thenThrow(new UniqueKeyDuplicatedException("Já existe um cliente registrado com esse CPF."));
        when(loginExterno.consultarCadastro("token-opaco"))
                .thenReturn(new LoginExternoPendenteOutDto("luffy@gmail.com", "Monkey D. Luffy"));

        mvc.perform(post("/web/cadastro/google")
                        .param("userName", "luffy_google").param("nomeCompleto", "Monkey D. Luffy")
                        .param("dataNascimento", "2000-05-05").param("sexo", "M")
                        .param("cpf", "52998224725").param("celular", "11999999999"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Já existe um cliente registrado com esse CPF.")));
    }

    @Test
    void cadastroComLoginPendenteExpiradoVoltaParaOLogin() throws Exception {
        when(loginExterno.concluirCadastro(any(), any())).thenThrow(new LoginExternoPendenteInvalidoException());

        mvc.perform(post("/web/cadastro/google").param("userName", "luffy_google"))
                .andExpect(redirectedUrl("/web/login?google=expirado"));
    }

    // ---- vinculo ----

    @Test
    void confirmacaoDoVinculoMostraOEmailEPedeASenha() throws Exception {
        when(loginExterno.consultarVinculo("token-opaco"))
                .thenReturn(new LoginExternoPendenteOutDto("luffy@gmail.com", "Monkey D. Luffy"));

        mvc.perform(get("/web/login/google/vincular"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("luffy@gmail.com")))
                .andExpect(content().string(containsString("type=\"password\"")));
    }

    @Test
    void vinculoConfirmadoGravaOsCookiesEApagaOPendente() throws Exception {
        when(loginExterno.confirmarVinculo("token-opaco", "senha-certa")).thenReturn(sessao);

        mvc.perform(post("/web/login/google/vincular").param("senha", "senha-certa"))
                .andExpect(redirectedUrl("/web/produtos"));

        verify(cookies).emitir(eq(sessao), any());
        verify(cookiePendente).limpar(any());
    }

    @Test
    void vinculoComSenhaErradaVoltaATelaSemApagarOPendente() throws Exception {
        when(loginExterno.confirmarVinculo(any(), any())).thenThrow(new CredenciaisInvalidasException());
        when(loginExterno.consultarVinculo("token-opaco"))
                .thenReturn(new LoginExternoPendenteOutDto("luffy@gmail.com", "Monkey D. Luffy"));

        mvc.perform(post("/web/login/google/vincular").param("senha", "errada"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Senha incorreta")))
                .andExpect(content().string(not(containsString("errada"))));
        verifyNoInteractions(cookies);
        verify(cookiePendente, never()).limpar(any());
    }

    @Test
    void vinculoComLoginPendenteExpiradoVoltaParaOLogin() throws Exception {
        when(loginExterno.confirmarVinculo(any(), any())).thenThrow(new LoginExternoPendenteInvalidoException());

        mvc.perform(post("/web/login/google/vincular").param("senha", "x"))
                .andExpect(redirectedUrl("/web/login?google=expirado"));
    }
}
