package br.com.fiap.rei_dos_piratas.application.service.impl;

import br.com.fiap.rei_dos_piratas.application.service.EmailService;
import br.com.fiap.rei_dos_piratas.application.service.SenhaService;
import br.com.fiap.rei_dos_piratas.domain.Enum.FinalidadeToken;
import br.com.fiap.rei_dos_piratas.domain.Enum.SexoEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.TipoConta;
import br.com.fiap.rei_dos_piratas.domain.Enum.TipoEmailEnum;
import br.com.fiap.rei_dos_piratas.domain.entity.Cliente;
import br.com.fiap.rei_dos_piratas.domain.entity.IdentidadeConta;
import br.com.fiap.rei_dos_piratas.domain.entity.SolicitacaoEmail;
import br.com.fiap.rei_dos_piratas.domain.entity.TokenEmitido;
import br.com.fiap.rei_dos_piratas.domain.entity.TokenUsuario;
import br.com.fiap.rei_dos_piratas.domain.exceptions.EnvioEmailException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.TokenInvalidoException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.ValidacaoException;
import br.com.fiap.rei_dos_piratas.domain.repository.ClienteRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.SessaoRepository;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import jakarta.validation.Validation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.slf4j.LoggerFactory;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RedefinicaoSenhaServiceImplTest {

    private static final Instant AGORA = Instant.parse("2026-12-15T13:00:00Z");
    private static final String URL_LOJA = "https://loja.test";
    private static final long CLIENTE_ID = 42L;
    private static final String EMAIL = "cliente@email.test";
    private static final String SENHA_NOVA = "NovaSenha123";

    private final ClienteRepository clientes = mock(ClienteRepository.class);
    private final SessaoRepository sessoes = mock(SessaoRepository.class);
    private final SenhaService senhas = mock(SenhaService.class);
    private final EmailService emails = mock(EmailService.class);
    private final ConfirmacaoEmailServiceImplTest.TokensEmMemoria tokens = new ConfirmacaoEmailServiceImplTest.TokensEmMemoria();
    private final ConfirmacaoEmailServiceImplTest.ExecutorFalso executor = new ConfirmacaoEmailServiceImplTest.ExecutorFalso();
    private final ListAppender<ILoggingEvent> logs = new ListAppender<>();

    private RedefinicaoSenhaServiceImpl service;
    private Cliente cliente;

    @BeforeEach
    void preparar() {
        service = servicoEm(AGORA);
        cliente = new Cliente("cliente", "Cliente Teste", EMAIL, "hash-antigo",
                LocalDate.of(1990, 1, 1), SexoEnum.F, "52998224725", "11987654321");
        cliente.setId(CLIENTE_ID);
        cliente.setUsuarioAtivo(true);
        cliente.confirmarEmail(AGORA.minus(Duration.ofDays(30)));
        when(clientes.findByEmail(EMAIL)).thenReturn(cliente);
        when(clientes.findById(CLIENTE_ID)).thenReturn(cliente);
        when(senhas.encode(anyString())).thenAnswer(inv -> "hash(" + inv.getArgument(0) + ")");
        logs.start();
        ((Logger) LoggerFactory.getLogger(RedefinicaoSenhaServiceImpl.class)).addAppender(logs);
    }

    @AfterEach
    void limpar() {
        ((Logger) LoggerFactory.getLogger(RedefinicaoSenhaServiceImpl.class)).detachAppender(logs);
    }

    private RedefinicaoSenhaServiceImpl servicoEm(Instant instante) {
        return new RedefinicaoSenhaServiceImpl(clientes, tokens, sessoes, senhas, emails,
                Validation.buildDefaultValidatorFactory().getValidator(), executor,
                Clock.fixed(instante, ZoneOffset.UTC), URL_LOJA);
    }

    private SolicitacaoEmail emailEnviado() {
        ArgumentCaptor<SolicitacaoEmail> captor = ArgumentCaptor.forClass(SolicitacaoEmail.class);
        verify(emails).enviar(captor.capture());
        return captor.getValue();
    }

    private String segredoDoLink(SolicitacaoEmail email) {
        String link = (String) email.variaveis().get("linkRedefinicao");
        return link.substring(link.indexOf("token=") + "token=".length());
    }

    /** Link emitido no instante informado, sem passar pelo e-mail. */
    private String linkEmitidoEm(Instant instante, FinalidadeToken finalidade) {
        TokenEmitido emitido = TokenUsuario.emitir(CLIENTE_ID, finalidade, instante);
        tokens.salvar(emitido.token());
        return emitido.segredo();
    }

    private Cliente clienteGravado() {
        ArgumentCaptor<Cliente> captor = ArgumentCaptor.forClass(Cliente.class);
        verify(clientes).update(captor.capture());
        return captor.getValue();
    }

    private String textoDosLogs() {
        return logs.list.stream().map(ILoggingEvent::getFormattedMessage).reduce("", (a, b) -> a + "\n" + b);
    }

    // --- pedido do link ---

    @Test
    void solicitarEnviaOLinkDeRedefinicaoComAValidadeEmMinutos() {
        service.solicitar(EMAIL);

        SolicitacaoEmail email = emailEnviado();
        assertThat(email.destinatario()).isSameAs(cliente);
        assertThat(email.tipo()).isEqualTo(TipoEmailEnum.RECUPERACAO_SENHA);
        assertThat(email.assunto()).isEqualTo("Redefinição de senha");
        assertThat(email.variaveis()).containsEntry("validadeMinutos", 60L);
        assertThat((String) email.variaveis().get("linkRedefinicao"))
                .startsWith(URL_LOJA + "/web/senha/redefinir?token=");
    }

    @Test
    void solicitarGuardaSoOHashDoSegredoComAFinalidadeDeRedefinicao() {
        service.solicitar(EMAIL);

        String segredo = segredoDoLink(emailEnviado());
        TokenUsuario gravado = tokens.porHash(TokenUsuario.hash(segredo));
        assertThat(gravado.getFinalidade()).isEqualTo(FinalidadeToken.REDEFINICAO_SENHA);
        assertThat(gravado.getClienteId()).isEqualTo(CLIENTE_ID);
        assertThat(gravado.getTokenHash()).isNotEqualTo(segredo);
    }

    @Test
    void solicitarAceitaOEmailComMaiusculasEEspacos() {
        service.solicitar("  Cliente@Email.TEST ");

        assertThat(emailEnviado().tipo()).isEqualTo(TipoEmailEnum.RECUPERACAO_SENHA);
    }

    @Test
    void solicitarEnviaOLinkMesmoComOEmailAindaPendente() {
        Cliente pendente = new Cliente("pendente", "Cliente Pendente", EMAIL, "hash-antigo",
                LocalDate.of(1990, 1, 1), SexoEnum.F, "52998224725", "11987654321");
        pendente.setId(CLIENTE_ID);
        pendente.setUsuarioAtivo(true);
        when(clientes.findByEmail(EMAIL)).thenReturn(pendente);

        service.solicitar(EMAIL);

        assertThat(emailEnviado().destinatario()).isSameAs(pendente);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "ninguem@email.test"})
    void solicitarSemContaNaoEnviaNemFalha(String email) {
        assertThatCode(() -> service.solicitar(email)).doesNotThrowAnyException();

        verify(emails, never()).enviar(any());
        assertThat(tokens.todos).isEmpty();
    }

    @Test
    void solicitarDeContaExcluidaNaoEnvia() {
        cliente.setUsuarioAtivo(false);

        service.solicitar(EMAIL);

        verify(emails, never()).enviar(any());
        assertThat(tokens.todos).isEmpty();
    }

    @Test
    void solicitarDeNovoEmMenosDeUmMinutoNaoEnviaOutroLink() {
        linkEmitidoEm(AGORA.minusSeconds(30), FinalidadeToken.REDEFINICAO_SENHA);

        service.solicitar(EMAIL);

        verify(emails, never()).enviar(any());
        assertThat(tokens.todos).hasSize(1);
    }

    @Test
    void linkDeConfirmacaoDeEmailRecenteNaoImpedeOPedidoDeRedefinicao() {
        linkEmitidoEm(AGORA.minusSeconds(30), FinalidadeToken.CONFIRMACAO_EMAIL);

        service.solicitar(EMAIL);

        assertThat(emailEnviado().tipo()).isEqualTo(TipoEmailEnum.RECUPERACAO_SENHA);
    }

    @Test
    void novoLinkInvalidaOsAnteriores() {
        String antigo = linkEmitidoEm(AGORA.minus(Duration.ofMinutes(5)), FinalidadeToken.REDEFINICAO_SENHA);

        service.solicitar(EMAIL);

        assertThat(tokens.porHash(TokenUsuario.hash(antigo)).getUsadoEm()).isEqualTo(AGORA);
        assertThat(service.linkValido(antigo)).isFalse();
    }

    @Test
    void solicitarEnviaOEmailForaDaTransacao() {
        java.util.List<Boolean> emTransacao = new java.util.ArrayList<>();
        when(emails.enviar(any())).thenAnswer(inv -> {
            emTransacao.add(executor.emTransacao);
            return null;
        });

        service.solicitar(EMAIL);

        assertThat(emTransacao).containsExactly(false);
    }

    @Test
    void falhaNoEnvioDoLinkNaoSobe() {
        when(emails.enviar(any())).thenThrow(new EnvioEmailException("SMTP indisponivel"));

        assertThatCode(() -> service.solicitar(EMAIL)).doesNotThrowAnyException();

        assertThat(textoDosLogs()).contains("[REDEFINICAO-SENHA]").contains("clienteId=" + CLIENTE_ID);
    }

    // --- validade do link ---

    @Test
    void linkRecemEmitidoEValido() {
        String segredo = linkEmitidoEm(AGORA, FinalidadeToken.REDEFINICAO_SENHA);

        assertThat(service.linkValido(segredo)).isTrue();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"desconhecido"})
    void linkVazioOuDesconhecidoNaoEValido(String segredo) {
        assertThat(service.linkValido(segredo)).isFalse();
    }

    @Test
    void linkExpiradoNaoEValido() {
        String segredo = linkEmitidoEm(AGORA.minus(Duration.ofMinutes(60)), FinalidadeToken.REDEFINICAO_SENHA);

        assertThat(service.linkValido(segredo)).isFalse();
    }

    @Test
    void linkDeConfirmacaoDeEmailNaoEValidoParaRedefinir() {
        String segredo = linkEmitidoEm(AGORA, FinalidadeToken.CONFIRMACAO_EMAIL);

        assertThat(service.linkValido(segredo)).isFalse();
    }

    @Test
    void consultarOLinkNaoGastaOLink() {
        String segredo = linkEmitidoEm(AGORA, FinalidadeToken.REDEFINICAO_SENHA);

        service.linkValido(segredo);

        assertThat(tokens.porHash(TokenUsuario.hash(segredo)).getUsadoEm()).isNull();
    }

    // --- redefinicao ---

    @Test
    void redefinirGravaOHashDaSenhaNova() {
        String segredo = linkEmitidoEm(AGORA, FinalidadeToken.REDEFINICAO_SENHA);

        service.redefinir(segredo, SENHA_NOVA);

        assertThat(clienteGravado().getSenha()).isEqualTo("hash(" + SENHA_NOVA + ")");
    }

    @Test
    void redefinirGastaOLink() {
        String segredo = linkEmitidoEm(AGORA, FinalidadeToken.REDEFINICAO_SENHA);

        service.redefinir(segredo, SENHA_NOVA);

        assertThat(tokens.porHash(TokenUsuario.hash(segredo)).getUsadoEm()).isEqualTo(AGORA);
        assertThatThrownBy(() -> service.redefinir(segredo, "OutraSenha123")).isInstanceOf(TokenInvalidoException.class);
    }

    @Test
    void redefinirEncerraTodasAsSessoesDoCliente() {
        String segredo = linkEmitidoEm(AGORA, FinalidadeToken.REDEFINICAO_SENHA);

        service.redefinir(segredo, SENHA_NOVA);

        verify(sessoes).revogarTodas(new IdentidadeConta(TipoConta.CLIENTE, CLIENTE_ID), AGORA);
    }

    @Test
    void redefinirConfirmaOEmailPendente() {
        Cliente pendente = new Cliente("pendente", "Cliente Pendente", EMAIL, "hash-antigo",
                LocalDate.of(1990, 1, 1), SexoEnum.F, "52998224725", "11987654321");
        pendente.setId(CLIENTE_ID);
        pendente.setUsuarioAtivo(true);
        when(clientes.findById(CLIENTE_ID)).thenReturn(pendente);
        String segredo = linkEmitidoEm(AGORA, FinalidadeToken.REDEFINICAO_SENHA);

        service.redefinir(segredo, SENHA_NOVA);

        assertThat(clienteGravado().getEmailConfirmadoEm()).isEqualTo(AGORA);
    }

    @Test
    void redefinirMantemAConfirmacaoAnteriorDoEmail() {
        Instant confirmadoEm = cliente.getEmailConfirmadoEm();
        String segredo = linkEmitidoEm(AGORA, FinalidadeToken.REDEFINICAO_SENHA);

        service.redefinir(segredo, SENHA_NOVA);

        assertThat(clienteGravado().getEmailConfirmadoEm()).isEqualTo(confirmadoEm);
    }

    @Test
    void redefinirInvalidaOutrosLinksAbertos() {
        String outro = linkEmitidoEm(AGORA.minusSeconds(120), FinalidadeToken.REDEFINICAO_SENHA);
        String segredo = linkEmitidoEm(AGORA, FinalidadeToken.REDEFINICAO_SENHA);

        service.redefinir(segredo, SENHA_NOVA);

        assertThat(service.linkValido(outro)).isFalse();
    }

    @Test
    void linkExpiradoERecusadoSemTrocarASenha() {
        String segredo = linkEmitidoEm(AGORA.minus(Duration.ofMinutes(61)), FinalidadeToken.REDEFINICAO_SENHA);

        assertThatThrownBy(() -> service.redefinir(segredo, SENHA_NOVA)).isInstanceOf(TokenInvalidoException.class);

        verify(clientes, never()).update(any());
        verify(sessoes, never()).revogarTodas(any(), any());
    }

    @Test
    void linkDeConfirmacaoDeEmailNaoRedefineASenha() {
        String segredo = linkEmitidoEm(AGORA, FinalidadeToken.CONFIRMACAO_EMAIL);

        assertThatThrownBy(() -> service.redefinir(segredo, SENHA_NOVA)).isInstanceOf(TokenInvalidoException.class);

        verify(clientes, never()).update(any());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"desconhecido"})
    void linkVazioOuDesconhecidoERecusado(String segredo) {
        assertThatThrownBy(() -> service.redefinir(segredo, SENHA_NOVA)).isInstanceOf(TokenInvalidoException.class);

        verify(clientes, never()).update(any());
    }

    @Test
    void contaExcluidaNaoRedefineASenha() {
        cliente.setUsuarioAtivo(false);
        String segredo = linkEmitidoEm(AGORA, FinalidadeToken.REDEFINICAO_SENHA);

        assertThatThrownBy(() -> service.redefinir(segredo, SENHA_NOVA)).isInstanceOf(TokenInvalidoException.class);

        verify(clientes, never()).update(any());
        verify(sessoes, never()).revogarTodas(any(), any());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"Curta12", "UmaSenhaComMaisDe20Car"})
    void senhaForaDaRegraGeraValidacaoSemGastarOLink(String senha) {
        String segredo = linkEmitidoEm(AGORA, FinalidadeToken.REDEFINICAO_SENHA);

        assertThatThrownBy(() -> service.redefinir(segredo, senha))
                .isInstanceOfSatisfying(ValidacaoException.class, e -> assertThat(e.getErros()).containsKey("senha"));

        assertThat(service.linkValido(segredo)).isTrue();
        verify(clientes, never()).update(any());
    }

    @Test
    void mensagemDeValidacaoNaoTrazASenhaInformada() {
        String segredo = linkEmitidoEm(AGORA, FinalidadeToken.REDEFINICAO_SENHA);

        assertThatThrownBy(() -> service.redefinir(segredo, "Curta12"))
                .isInstanceOfSatisfying(ValidacaoException.class,
                        e -> assertThat(e.getErros().toString()).doesNotContain("Curta12"));
    }

    @Test
    void logsNaoExpoemSegredoEmailNemSenha() {
        service.solicitar(EMAIL);
        String segredo = segredoDoLink(emailEnviado());
        service.redefinir(segredo, SENHA_NOVA);
        assertThatThrownBy(() -> service.redefinir(segredo, SENHA_NOVA)).isInstanceOf(TokenInvalidoException.class);

        assertThat(textoDosLogs())
                .contains("[REDEFINICAO-SENHA]")
                .doesNotContain(segredo)
                .doesNotContain(TokenUsuario.hash(segredo))
                .doesNotContain(EMAIL)
                .doesNotContain(SENHA_NOVA);
    }
}
