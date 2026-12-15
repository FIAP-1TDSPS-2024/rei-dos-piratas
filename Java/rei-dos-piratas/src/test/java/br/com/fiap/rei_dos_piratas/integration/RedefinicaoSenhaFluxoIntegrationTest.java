package br.com.fiap.rei_dos_piratas.integration;

import br.com.fiap.rei_dos_piratas.domain.gateway.GatewayEmail;
import br.com.fiap.rei_dos_piratas.domain.gateway.MensagemEmail;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** "Esqueci minha senha" de ponta a ponta (H2 + Flyway, modelo de e-mail real); so o SMTP e simulado. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class RedefinicaoSenhaFluxoIntegrationTest {

    private static final Pattern LINK = Pattern.compile(
            "href=\"https://loja\\.rei-dos-piratas\\.test/web/senha/redefinir\\?token=([A-Za-z0-9_-]+)\"");
    private static final String EMAIL = "fluxo-senha@example.com";
    private static final String SENHA_ANTIGA = "SenhaSegura123";
    private static final String SENHA_NOVA = "SenhaNova456";

    @Autowired MockMvc mvc;
    @Autowired EntityManager em;
    @Autowired ObjectMapper mapper;
    @MockBean GatewayEmail gatewayEmail;

    @BeforeEach
    void clienteConfirmado() throws Exception {
        mvc.perform(post("/auth/cadastro").contentType(MediaType.APPLICATION_JSON).content("""
                {"user_name":"cliente_senha", "nome_completo":"Cliente Senha", "email":"%s",
                 "senha":"%s", "data_nascimento":"1990-01-01", "sexo":"F",
                 "cpf":"52998224725", "celular":"11987654321"}
                """.formatted(EMAIL, SENHA_ANTIGA)))
                .andExpect(status().isCreated());
        em.createNativeQuery("UPDATE CLIENTES SET email_confirmado_em = CURRENT_TIMESTAMP WHERE email = :email")
                .setParameter("email", EMAIL).executeUpdate();
        em.flush();
        em.clear();
        org.mockito.Mockito.clearInvocations(gatewayEmail);
    }

    private ResultActions login(String senha) throws Exception {
        return mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(EMAIL, senha)));
    }

    private String pedirLink() throws Exception {
        mvc.perform(post("/auth/senha/recuperar").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\"}".formatted(EMAIL)))
                .andExpect(status().isAccepted());
        ArgumentCaptor<MensagemEmail> mensagem = ArgumentCaptor.forClass(MensagemEmail.class);
        verify(gatewayEmail).enviar(mensagem.capture());
        assertThat(mensagem.getValue().destino()).isEqualTo(EMAIL);
        assertThat(mensagem.getValue().assunto()).isEqualTo("Redefinição de senha");
        Matcher link = LINK.matcher(mensagem.getValue().html());
        assertThat(link.find()).as("link de redefinicao no e-mail").isTrue();
        return link.group(1);
    }

    private ResultActions redefinir(String token, String senha) throws Exception {
        return mvc.perform(post("/auth/senha/redefinir").contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("token", token, "senha", senha))));
    }

    @Test
    void senhaNovaPeloLinkEntraEASenhaAntigaNaoEntraMais() throws Exception {
        String token = pedirLink();

        redefinir(token, SENHA_NOVA).andExpect(status().isNoContent());
        em.flush();
        em.clear();

        login(SENHA_NOVA).andExpect(status().isOk()).andExpect(jsonPath("$.token").isNotEmpty());
        login(SENHA_ANTIGA).andExpect(status().isUnauthorized());
    }

    @Test
    void oLinkSoServeUmaVez() throws Exception {
        String token = pedirLink();
        redefinir(token, SENHA_NOVA).andExpect(status().isNoContent());

        redefinir(token, "OutraSenha789").andExpect(status().isBadRequest());
    }

    @Test
    void trocarASenhaEncerraAsSessoesAbertas() throws Exception {
        String refresh = mapper.readTree(login(SENHA_ANTIGA).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString()).get("refresh_token").asText();
        String token = pedirLink();

        redefinir(token, SENHA_NOVA).andExpect(status().isNoContent());
        em.flush();
        em.clear();

        mvc.perform(post("/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("refresh_token", refresh))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void senhaForaDaRegraNaoGastaOLink() throws Exception {
        String token = pedirLink();

        redefinir(token, "Curta12").andExpect(status().isBadRequest()).andExpect(jsonPath("$.senha").exists());
        redefinir(token, SENHA_NOVA).andExpect(status().isNoContent());
    }

    @Test
    void oBancoGuardaSoOHashDoTokenDoLink() throws Exception {
        String token = pedirLink();

        Object hash = em.createNativeQuery("SELECT t.token_hash FROM TOKENS_USUARIO t "
                        + "JOIN CLIENTES c ON c.id = t.cliente_id WHERE c.email = :email AND t.finalidade = 'REDEFINICAO_SENHA'")
                .setParameter("email", EMAIL).getSingleResult();
        assertThat(hash).isNotEqualTo(token)
                .isEqualTo(br.com.fiap.rei_dos_piratas.domain.entity.TokenUsuario.hash(token));
    }
}
