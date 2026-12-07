package br.com.fiap.rei_dos_piratas.integration;

import br.com.fiap.rei_dos_piratas.application.service.EmailService;
import br.com.fiap.rei_dos_piratas.domain.Enum.TipoEmailEnum;
import br.com.fiap.rei_dos_piratas.domain.entity.Email;
import br.com.fiap.rei_dos_piratas.domain.entity.SolicitacaoEmail;
import br.com.fiap.rei_dos_piratas.domain.exceptions.EnvioEmailException;
import br.com.fiap.rei_dos_piratas.domain.gateway.GatewayEmail;
import br.com.fiap.rei_dos_piratas.domain.gateway.MensagemEmail;
import br.com.fiap.rei_dos_piratas.domain.repository.EmailRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.FuncionarioRepository;
import br.com.fiap.rei_dos_piratas.infrastructure.repository.JpaEmailEntityRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

/** Fluxo completo com os beans reais (modelo Thymeleaf da aplicação, banco H2); só o SMTP é simulado. */
@SpringBootTest
class EmailEnvioIntegrationTest {

    private static final long FUNCIONARIO_ID = 1L;

    @Autowired EmailService emailService;
    @Autowired EmailRepository emails;
    @Autowired FuncionarioRepository funcionarios;
    @Autowired JpaEmailEntityRepository emailsJpa;
    @MockBean GatewayEmail gatewayEmail;

    /** O servico confirma as proprias transacoes: o teste limpa o que gravou. */
    @AfterEach
    void limpar() {
        emailsJpa.deleteAll();
    }

    private SolicitacaoEmail recuperacaoDeSenha() {
        return new SolicitacaoEmail(funcionarios.findById(FUNCIONARIO_ID), TipoEmailEnum.RECUPERACAO_SENHA,
                "Redefinição de senha", Map.of("linkRedefinicao", "https://loja.test/redefinir?t=abc",
                "validadeMinutos", 30));
    }

    @Test
    void enviaComOModeloDaAplicacaoEGravaAData() {
        Email enviado = emailService.enviar(recuperacaoDeSenha());

        ArgumentCaptor<MensagemEmail> mensagem = ArgumentCaptor.forClass(MensagemEmail.class);
        verify(gatewayEmail).enviar(mensagem.capture());
        assertThat(mensagem.getValue().html())
                .contains("Rei dos Piratas")
                .contains("href=\"https://loja.test/redefinir?t=abc\"")
                .contains("href=\"https://loja.rei-dos-piratas.test\"");

        Email gravado = emails.findById(enviado.getId());
        assertThat(gravado.foiEnviado()).isTrue();
        assertThat(gravado.getTexto()).isEqualTo(mensagem.getValue().html());
    }

    @Test
    void falhaDoProvedorDeixaOEmailGravadoSemDataDeEnvio() {
        doThrow(new EnvioEmailException("SMTP indisponível")).when(gatewayEmail).enviar(any());

        SolicitacaoEmail solicitacao = recuperacaoDeSenha();

        assertThatThrownBy(() -> emailService.enviar(solicitacao)).isInstanceOf(EnvioEmailException.class);

        assertThat(emailsJpa.findAll()).singleElement()
                .satisfies(email -> assertThat(email.getDataEnvio()).isNull());
    }
}
