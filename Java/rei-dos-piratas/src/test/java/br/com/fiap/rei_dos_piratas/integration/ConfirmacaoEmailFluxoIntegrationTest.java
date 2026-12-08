package br.com.fiap.rei_dos_piratas.integration;

import br.com.fiap.rei_dos_piratas.domain.exceptions.EnvioEmailException;
import br.com.fiap.rei_dos_piratas.domain.gateway.GatewayEmail;
import br.com.fiap.rei_dos_piratas.domain.gateway.MensagemEmail;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Cadastro com senha de ponta a ponta (H2 + Flyway, modelo de e-mail real); so o SMTP e simulado. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ConfirmacaoEmailFluxoIntegrationTest {

    private static final Pattern LINK = Pattern.compile(
            "href=\"https://loja\\.rei-dos-piratas\\.test/web/cadastro/confirmar\\?token=([A-Za-z0-9_-]+)\"");
    private static final String EMAIL = "fluxo-confirmacao@example.com";

    @Autowired MockMvc mvc;
    @Autowired EntityManager em;
    @MockBean GatewayEmail gatewayEmail;

    private void cadastrar() throws Exception {
        mvc.perform(post("/auth/cadastro").contentType(MediaType.APPLICATION_JSON).content("""
                {"user_name":"cliente_fluxo", "nome_completo":"Cliente Fluxo", "email":"%s",
                 "senha":"SenhaSegura123", "data_nascimento":"1990-01-01", "sexo":"F",
                 "cpf":"52998224725", "celular":"11987654321"}
                """.formatted(EMAIL)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").doesNotExist());
    }

    private String tokenDoEmailEnviado() {
        ArgumentCaptor<MensagemEmail> mensagem = ArgumentCaptor.forClass(MensagemEmail.class);
        verify(gatewayEmail).enviar(mensagem.capture());
        assertThat(mensagem.getValue().destino()).isEqualTo(EMAIL);
        Matcher link = LINK.matcher(mensagem.getValue().html());
        assertThat(link.find()).as("link de confirmacao no e-mail").isTrue();
        return link.group(1);
    }

    private org.springframework.test.web.servlet.ResultActions login() throws Exception {
        return mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"%s\",\"password\":\"SenhaSegura123\"}".formatted(EMAIL)));
    }

    @Test
    void cadastroSoEntraDepoisDeAbrirOLinkDoEmail() throws Exception {
        cadastrar();
        String token = tokenDoEmailEnviado();

        login().andExpect(status().isForbidden()).andExpect(jsonPath("$.token").doesNotExist());

        mvc.perform(get("/web/cadastro/confirmar").param("token", token))
                .andExpect(redirectedUrl("/web/login?confirmado"));
        em.flush();
        em.clear();

        login().andExpect(status().isOk()).andExpect(jsonPath("$.token").isNotEmpty());
        mvc.perform(get("/web/cadastro/confirmar").param("token", token))
                .andExpect(redirectedUrl("/web/cadastro/confirmacao?link=invalido"));
    }

    @Test
    void oBancoGuardaSoOHashDoTokenDoLink() throws Exception {
        cadastrar();
        String token = tokenDoEmailEnviado();

        Object hash = em.createNativeQuery("SELECT t.token_hash FROM TOKENS_USUARIO t "
                + "JOIN CLIENTES c ON c.id = t.cliente_id WHERE c.email = :email")
                .setParameter("email", EMAIL).getSingleResult();
        assertThat(hash).isNotEqualTo(token)
                .isEqualTo(br.com.fiap.rei_dos_piratas.domain.entity.TokenUsuario.hash(token));
    }

    @Test
    void falhaDoSmtpNaoDesfazOCadastro() throws Exception {
        doThrow(new EnvioEmailException("SMTP indisponível")).when(gatewayEmail).enviar(any());

        cadastrar();
        em.flush();
        em.clear();

        Number clientes = (Number) em.createNativeQuery("SELECT COUNT(*) FROM CLIENTES WHERE email = :email")
                .setParameter("email", EMAIL).getSingleResult();
        assertThat(clientes.intValue()).isEqualTo(1);
        login().andExpect(status().isForbidden());
    }
}
