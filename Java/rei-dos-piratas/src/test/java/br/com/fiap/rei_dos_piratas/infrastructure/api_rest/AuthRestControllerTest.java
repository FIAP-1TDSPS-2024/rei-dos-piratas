package br.com.fiap.rei_dos_piratas.infrastructure.api_rest;

import br.com.fiap.rei_dos_piratas.domain.Enum.SexoEnum;
import br.com.fiap.rei_dos_piratas.infrastructure.security.JwtUtil;
import br.com.fiap.rei_dos_piratas.application.service.AutenticacaoService;
import br.com.fiap.rei_dos_piratas.interfaces.controller.AuthController;
import br.com.fiap.rei_dos_piratas.interfaces.dto.usuarios.AuthResponse;
import br.com.fiap.rei_dos_piratas.interfaces.dto.usuarios.CadastroResponse;
import br.com.fiap.rei_dos_piratas.domain.exceptions.EmailNaoConfirmadoException;
import br.com.fiap.rei_dos_piratas.interfaces.dto.usuarios.ClienteInDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.usuarios.LoginRequest;
import br.com.fiap.rei_dos_piratas.interfaces.dto.usuarios.ClienteOutDto;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AuthRestController.class)
@AutoConfigureMockMvc(addFilters = false)
class AuthRestControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private AuthController authController;

    @MockBean
    private JwtUtil jwtUtil;

    @MockBean
    private AutenticacaoService autenticacaoService;

    @Test
    void loginCliente_DeveRetornarToken() throws Exception {
        LoginRequest request = new LoginRequest("joao@example.com", "senha123");

        // Criar ClienteOutDto para o mock
        ClienteOutDto clienteOutDto = new ClienteOutDto(
                1L,
                "joao",
                "João Silva",
                "11111112398",
                "joao@example.com",
                "11987654321",
                true,
                LocalDate.now(),
                LocalDate.of(1990, 1, 1),
                br.com.fiap.rei_dos_piratas.domain.Enum.SexoEnum.M,
                null
        );

        AuthResponse response = new AuthResponse("token-abc", clienteOutDto, null, java.util.List.of("CLIENT"), "refresh-abc", java.time.Instant.now().plusSeconds(604800));

        when(authController.login(any(LoginRequest.class))).thenReturn(response);

        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

        mockMvc.perform(post("/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("token-abc"))
                .andExpect(jsonPath("$.cliente.user_name").value("joao"))
                .andExpect(jsonPath("$.cliente.email").value("joao@example.com"))
                .andExpect(jsonPath("$.roles[0]").value("CLIENT"));
    }

    @Test
    void cadastroCliente_DeveResponderCriadoSemTokensAteConfirmarOEmail() throws Exception {
        ClienteInDto in = new ClienteInDto("jonas", "Jonas Silva", "joao@example.com", "SenhaSegura123",
                java.time.LocalDate.of(1990, 1, 1), SexoEnum.M, "52998224725", "11987654321");
        when(authController.cadastrar(any(ClienteInDto.class)))
                .thenReturn(new CadastroResponse(CadastroResponse.MENSAGEM_CONFIRMACAO));

        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

        mockMvc.perform(post("/auth/cadastro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(in)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.mensagem").value(CadastroResponse.MENSAGEM_CONFIRMACAO))
                .andExpect(jsonPath("$.token").doesNotExist())
                .andExpect(jsonPath("$.refresh_token").doesNotExist());
    }

    @Test
    void reenviarConfirmacao_DeveResponderAceitoSemRevelarSeAContaExiste() throws Exception {
        mockMvc.perform(post("/auth/confirmacao-email/reenviar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"joao@example.com\"}"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.mensagem").exists());

        verify(authController).reenviarConfirmacao("joao@example.com");
    }

    @Test
    void reenviarConfirmacao_SemEmailValido_DeveResponder400() throws Exception {
        mockMvc.perform(post("/auth/confirmacao-email/reenviar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"nao-e-email\"}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(authController);
    }

    @Test
    void loginComEmailNaoConfirmado_DeveResponder403ComOrientacao() throws Exception {
        when(authController.login(any(LoginRequest.class))).thenThrow(new EmailNaoConfirmadoException());

        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"joao@example.com\",\"password\":\"senha123\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value(new EmailNaoConfirmadoException().getMessage()));
    }

    // --- esqueci minha senha ---

    @Test
    void recuperarSenha_DeveResponderAceitoSemRevelarSeAContaExiste() throws Exception {
        mockMvc.perform(post("/auth/senha/recuperar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"joao@example.com\"}"))
                .andExpect(status().isAccepted())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.mensagem").exists());

        verify(authController).solicitarRedefinicaoSenha("joao@example.com");
    }

    @Test
    void recuperarSenha_SemEmailValido_DeveResponder400() throws Exception {
        mockMvc.perform(post("/auth/senha/recuperar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"nao-e-email\"}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(authController);
    }

    @Test
    void redefinirSenha_DeveTrocarASenhaEResponder204() throws Exception {
        mockMvc.perform(post("/auth/senha/redefinir")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"segredo-do-link\",\"senha\":\"NovaSenha123\"}"))
                .andExpect(status().isNoContent())
                .andExpect(header().string("Cache-Control", "no-store"));

        verify(authController).redefinirSenha("segredo-do-link", "NovaSenha123");
    }

    @Test
    void redefinirSenha_ComLinkInvalido_DeveResponder400ComOrientacao() throws Exception {
        org.mockito.Mockito.doThrow(new br.com.fiap.rei_dos_piratas.domain.exceptions.TokenInvalidoException())
                .when(authController).redefinirSenha(any(), any());

        mockMvc.perform(post("/auth/senha/redefinir")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"vencido\",\"senha\":\"NovaSenha123\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Peça um novo link")));
    }

    @Test
    void redefinirSenha_ComSenhaForaDaRegra_DeveResponder400SemDevolverASenha() throws Exception {
        org.mockito.Mockito.doThrow(new br.com.fiap.rei_dos_piratas.domain.exceptions.ValidacaoException(
                        java.util.Map.of("senha", "A senha deve possuir de 8 a 20 caracteres")))
                .when(authController).redefinirSenha(any(), any());

        String corpo = mockMvc.perform(post("/auth/senha/redefinir")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"segredo-do-link\",\"senha\":\"Curta12\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.senha").exists())
                .andReturn().getResponse().getContentAsString();

        org.assertj.core.api.Assertions.assertThat(corpo).doesNotContain("Curta12").doesNotContain("segredo-do-link");
    }

    @Test
    void redefinirSenha_SemTokenOuSemSenha_DeveResponder400() throws Exception {
        mockMvc.perform(post("/auth/senha/redefinir")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"\",\"senha\":\"\"}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(authController);
    }
}
