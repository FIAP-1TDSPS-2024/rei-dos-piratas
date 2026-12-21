package br.com.fiap.rei_dos_piratas.application.service.impl;

import br.com.fiap.rei_dos_piratas.application.service.ClienteService;
import br.com.fiap.rei_dos_piratas.application.service.EmailService;
import br.com.fiap.rei_dos_piratas.domain.Enum.FinalidadeToken;
import br.com.fiap.rei_dos_piratas.domain.Enum.SexoEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.TipoEmailEnum;
import br.com.fiap.rei_dos_piratas.domain.entity.Cliente;
import br.com.fiap.rei_dos_piratas.domain.entity.SolicitacaoEmail;
import br.com.fiap.rei_dos_piratas.domain.entity.TokenUsuario;
import br.com.fiap.rei_dos_piratas.domain.exceptions.EnvioEmailException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.TokenInvalidoException;
import br.com.fiap.rei_dos_piratas.domain.gateway.ExecutorTransacional;
import br.com.fiap.rei_dos_piratas.domain.repository.ClienteRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.TokenUsuarioRepository;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.slf4j.LoggerFactory;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ConfirmacaoEmailServiceImplTest {

    private static final Instant AGORA = Instant.parse("2026-12-08T13:00:00Z");
    private static final String URL_LOJA = "https://loja.test";
    private static final long CLIENTE_ID = 42L;
    private static final String EMAIL = "cliente@email.test";

    private final ClienteService clienteService = mock(ClienteService.class);
    private final ClienteRepository clientes = mock(ClienteRepository.class);
    private final EmailService emails = mock(EmailService.class);
    private final TokensEmMemoria tokens = new TokensEmMemoria();
    private final ExecutorFalso executor = new ExecutorFalso();
    private final ListAppender<ILoggingEvent> logs = new ListAppender<>();

    private ConfirmacaoEmailServiceImpl service;

    @BeforeEach
    void preparar() {
        service = new ConfirmacaoEmailServiceImpl(clienteService, clientes, tokens, emails, executor,
                Clock.fixed(AGORA, ZoneOffset.UTC), URL_LOJA);
        logs.start();
        ((Logger) LoggerFactory.getLogger(ConfirmacaoEmailServiceImpl.class)).addAppender(logs);
    }

    @AfterEach
    void limpar() {
        ((Logger) LoggerFactory.getLogger(ConfirmacaoEmailServiceImpl.class)).detachAppender(logs);
    }

    private Cliente cliente() {
        Cliente cliente = new Cliente("cliente", "Cliente Teste", EMAIL, "hash-da-senha",
                LocalDate.of(1990, 1, 1), SexoEnum.F, "52998224725", "11987654321");
        cliente.setId(CLIENTE_ID);
        return cliente;
    }

    private SolicitacaoEmail emailEnviado() {
        ArgumentCaptor<SolicitacaoEmail> captor = ArgumentCaptor.forClass(SolicitacaoEmail.class);
        verify(emails).enviar(captor.capture());
        return captor.getValue();
    }

    private String segredoDoLink(SolicitacaoEmail email) {
        String link = (String) email.variaveis().get("linkConfirmacao");
        return link.substring(link.indexOf("token=") + "token=".length());
    }

    private String textoDosLogs() {
        return logs.list.stream().map(ILoggingEvent::getFormattedMessage).reduce("", (a, b) -> a + "\n" + b);
    }

    // --- expiração de cadastros pendentes ---

    private static final LocalDate LIMITE_CADASTRO = LocalDate.of(2026, 12, 1);

    private Cliente clientePendente(long id) {
        Cliente cliente = cliente();
        cliente.setId(id);
        when(clientes.findById(id)).thenReturn(cliente);
        return cliente;
    }

    @Test
    void expirarCadastrosPendentesApagaOsCadastrosNuncaConfirmados() {
        clientePendente(1L);
        clientePendente(2L);
        when(clientes.findPendentesCadastradosAntes(LIMITE_CADASTRO)).thenReturn(List.of(1L, 2L));
        when(clientes.excluirCadastroPendente(any())).thenReturn(true);

        int apagados = service.expirarCadastrosPendentes(LIMITE_CADASTRO);

        assertThat(apagados).isEqualTo(2);
        verify(clientes).excluirCadastroPendente(1L);
        verify(clientes).excluirCadastroPendente(2L);
    }

    @Test
    void expirarCadastrosPendentesApagaDentroDeTransacao() {
        clientePendente(1L);
        when(clientes.findPendentesCadastradosAntes(LIMITE_CADASTRO)).thenReturn(List.of(1L));
        when(clientes.excluirCadastroPendente(1L)).thenAnswer(inv -> {
            assertThat(executor.emTransacao).isTrue();
            return true;
        });

        service.expirarCadastrosPendentes(LIMITE_CADASTRO);

        verify(clientes).excluirCadastroPendente(1L);
    }

    @Test
    void expirarCadastrosPendentesNaoApagaQuemConfirmouNoMeioDoCaminho() {
        Cliente cliente = clientePendente(1L);
        cliente.setEmailConfirmadoEm(AGORA);
        when(clientes.findPendentesCadastradosAntes(LIMITE_CADASTRO)).thenReturn(List.of(1L));

        int apagados = service.expirarCadastrosPendentes(LIMITE_CADASTRO);

        assertThat(apagados).isZero();
        verify(clientes, never()).excluirCadastroPendente(any());
    }

    @Test
    void expirarCadastrosPendentesNaoContaCadastroQueORepositorioRecusou() {
        clientePendente(1L);
        when(clientes.findPendentesCadastradosAntes(LIMITE_CADASTRO)).thenReturn(List.of(1L));
        when(clientes.excluirCadastroPendente(1L)).thenReturn(false);

        assertThat(service.expirarCadastrosPendentes(LIMITE_CADASTRO)).isZero();
    }

    @Test
    void expirarCadastrosPendentesFalhaEmUmNaoImpedeOsOutros() {
        clientePendente(1L);
        clientePendente(2L);
        when(clientes.findPendentesCadastradosAntes(LIMITE_CADASTRO)).thenReturn(List.of(1L, 2L));
        when(clientes.excluirCadastroPendente(1L)).thenThrow(new RuntimeException("falha no banco"));
        when(clientes.excluirCadastroPendente(2L)).thenReturn(true);

        int apagados = service.expirarCadastrosPendentes(LIMITE_CADASTRO);

        assertThat(apagados).isEqualTo(1);
        assertThat(textoDosLogs()).contains("clienteId=1").doesNotContain(EMAIL);
    }

    @Test
    void expirarCadastrosPendentesIgnoraClienteQueNaoExisteMais() {
        when(clientes.findPendentesCadastradosAntes(LIMITE_CADASTRO)).thenReturn(List.of(1L));
        when(clientes.findById(1L)).thenThrow(new java.util.NoSuchElementException());

        assertThat(service.expirarCadastrosPendentes(LIMITE_CADASTRO)).isZero();
        verify(clientes, never()).excluirCadastroPendente(any());
    }

    @Test
    void expirarCadastrosPendentesNaoLogaOEmail() {
        clientePendente(1L);
        when(clientes.findPendentesCadastradosAntes(LIMITE_CADASTRO)).thenReturn(List.of(1L));
        when(clientes.excluirCadastroPendente(1L)).thenReturn(true);

        service.expirarCadastrosPendentes(LIMITE_CADASTRO);

        assertThat(textoDosLogs()).contains("clienteId=1").doesNotContain(EMAIL);
    }

    // --- cadastro ---

    @Test
    void cadastrarCriaOClienteEEnviaOLinkDeConfirmacao() {
        when(clienteService.create(any())).thenReturn(cliente());

        Cliente criado = service.cadastrar(cliente());

        assertThat(criado.getId()).isEqualTo(CLIENTE_ID);
        SolicitacaoEmail email = emailEnviado();
        assertThat(email.tipo()).isEqualTo(TipoEmailEnum.CONFIRMACAO_EMAIL);
        assertThat(email.destinatario().getId()).isEqualTo(CLIENTE_ID);
        assertThat(email.variaveis()).containsEntry("validadeHoras", 24L);
        assertThat((String) email.variaveis().get("linkConfirmacao"))
                .startsWith(URL_LOJA + "/web/cadastro/confirmar?token=");
    }

    @Test
    void oBancoGuardaSoOHashDoSegredoEnviadoNoLink() {
        when(clienteService.create(any())).thenReturn(cliente());

        service.cadastrar(cliente());

        String segredo = segredoDoLink(emailEnviado());
        assertThat(tokens.todos).singleElement().satisfies(token -> {
            assertThat(token.getTokenHash()).isEqualTo(TokenUsuario.hash(segredo));
            assertThat(token.getClienteId()).isEqualTo(CLIENTE_ID);
            assertThat(token.getExpiraEm()).isEqualTo(AGORA.plus(Duration.ofHours(24)));
        });
    }

    @Test
    void oEmailEEnviadoForaDeTransacao() {
        when(clienteService.create(any())).thenReturn(cliente());
        List<Boolean> emTransacaoNoEnvio = new ArrayList<>();
        when(emails.enviar(any())).thenAnswer(inv -> {
            emTransacaoNoEnvio.add(executor.emTransacao);
            return null;
        });

        service.cadastrar(cliente());

        assertThat(emTransacaoNoEnvio).containsExactly(false);
    }

    @Test
    void falhaNoEnvioNaoDesfazOCadastro() {
        when(clienteService.create(any())).thenReturn(cliente());
        when(emails.enviar(any())).thenThrow(new EnvioEmailException("SMTP indisponível"));

        Cliente criado = service.cadastrar(cliente());

        assertThat(criado.getId()).isEqualTo(CLIENTE_ID);
        assertThat(tokens.todos).hasSize(1);
        assertThat(logs.list).anySatisfy(e -> assertThat(e.getLevel().toString()).isEqualTo("ERROR"));
    }

    @Test
    void cadastroInvalidoNaoEnviaEmail() {
        when(clienteService.create(any())).thenThrow(new br.com.fiap.rei_dos_piratas.domain.exceptions
                .ValidacaoException(java.util.Map.of("cpf", "Insira um CPF válido")));

        assertThatThrownBy(() -> service.cadastrar(cliente()))
                .isInstanceOf(br.com.fiap.rei_dos_piratas.domain.exceptions.ValidacaoException.class);
        verify(emails, never()).enviar(any());
        assertThat(tokens.todos).isEmpty();
    }

    // --- confirmacao ---

    private String emitirToken(Instant criadoEm) {
        var emitido = TokenUsuario.emitir(CLIENTE_ID, FinalidadeToken.CONFIRMACAO_EMAIL, criadoEm);
        tokens.salvar(emitido.token());
        return emitido.segredo();
    }

    @Test
    void confirmarComLinkValidoConfirmaOEmailDoCliente() {
        String segredo = emitirToken(AGORA.minus(Duration.ofHours(1)));
        when(clientes.findById(CLIENTE_ID)).thenReturn(cliente());

        service.confirmar(segredo);

        ArgumentCaptor<Cliente> atualizado = ArgumentCaptor.forClass(Cliente.class);
        verify(clientes).update(atualizado.capture());
        assertThat(atualizado.getValue().getEmailConfirmadoEm()).isEqualTo(AGORA);
        assertThat(tokens.todos).singleElement()
                .satisfies(t -> assertThat(t.getUsadoEm()).isEqualTo(AGORA));
    }

    @Test
    void confirmarInvalidaOsOutrosLinksAbertos() {
        String antigo = emitirToken(AGORA.minus(Duration.ofHours(2)));
        String novo = emitirToken(AGORA.minus(Duration.ofHours(1)));
        when(clientes.findById(CLIENTE_ID)).thenReturn(cliente());

        service.confirmar(novo);

        assertThat(tokens.todos).allSatisfy(t -> assertThat(t.getUsadoEm()).isNotNull());
        assertThatThrownBy(() -> service.confirmar(antigo)).isInstanceOf(TokenInvalidoException.class);
    }

    @Test
    void confirmarComLinkExpiradoERecusado() {
        String segredo = emitirToken(AGORA.minus(Duration.ofHours(24)));

        assertThatThrownBy(() -> service.confirmar(segredo)).isInstanceOf(TokenInvalidoException.class);
        verify(clientes, never()).update(any());
    }

    @Test
    void confirmarComLinkJaUsadoERecusado() {
        String segredo = emitirToken(AGORA.minus(Duration.ofHours(1)));
        when(clientes.findById(CLIENTE_ID)).thenReturn(cliente());
        service.confirmar(segredo);

        assertThatThrownBy(() -> service.confirmar(segredo)).isInstanceOf(TokenInvalidoException.class);
    }

    @Test
    void confirmarComLinkDesconhecidoOuVazioERecusado() {
        assertThatThrownBy(() -> service.confirmar("desconhecido")).isInstanceOf(TokenInvalidoException.class);
        assertThatThrownBy(() -> service.confirmar("")).isInstanceOf(TokenInvalidoException.class);
        assertThatThrownBy(() -> service.confirmar(null)).isInstanceOf(TokenInvalidoException.class);
        verify(clientes, never()).update(any());
    }

    // --- reenvio ---

    @Test
    void reenviarParaEmailDesconhecidoNaoFazNadaNemFalha() {
        when(clientes.findByEmail(EMAIL)).thenReturn(null);

        assertThatCode(() -> service.reenviar(EMAIL)).doesNotThrowAnyException();
        verify(emails, never()).enviar(any());
    }

    @Test
    void reenviarParaClienteJaConfirmadoNaoEnvia() {
        Cliente confirmado = cliente();
        confirmado.confirmarEmail(AGORA.minus(Duration.ofDays(1)));
        when(clientes.findByEmail(EMAIL)).thenReturn(confirmado);

        service.reenviar(EMAIL);

        verify(emails, never()).enviar(any());
    }

    @Test
    void reenviarParaContaExcluidaNaoEnvia() {
        Cliente excluido = cliente();
        excluido.setUsuarioAtivo(false);
        when(clientes.findByEmail(EMAIL)).thenReturn(excluido);

        service.reenviar(EMAIL);

        verify(emails, never()).enviar(any());
    }

    @Test
    void reenviarMenosDeUmMinutoDepoisDoUltimoLinkNaoEnvia() {
        emitirToken(AGORA.minusSeconds(59));
        when(clientes.findByEmail(EMAIL)).thenReturn(cliente());

        service.reenviar(EMAIL);

        verify(emails, never()).enviar(any());
        assertThat(tokens.todos).hasSize(1);
    }

    @Test
    void reenviarDepoisDeUmMinutoInvalidaOLinkAnteriorEEnviaOutro() {
        String anterior = emitirToken(AGORA.minusSeconds(60));
        when(clientes.findByEmail(EMAIL)).thenReturn(cliente());

        service.reenviar(EMAIL);

        String novo = segredoDoLink(emailEnviado());
        assertThat(novo).isNotEqualTo(anterior);
        assertThat(tokens.porHash(TokenUsuario.hash(anterior)).getUsadoEm()).isEqualTo(AGORA);
        assertThat(tokens.porHash(TokenUsuario.hash(novo)).getUsadoEm()).isNull();
    }

    @Test
    void reenviarNormalizaOEmailInformado() {
        when(clientes.findByEmail(EMAIL)).thenReturn(cliente());

        service.reenviar("  Cliente@Email.TEST ");

        verify(emails).enviar(any());
    }

    @Test
    void reenviarComEmailVazioNaoFazNada() {
        service.reenviar("  ");
        service.reenviar(null);

        verify(clientes, never()).findByEmail(any());
        verify(emails, never()).enviar(any());
    }

    @Test
    void logsNaoExpoemEmailNemSegredo() {
        when(clienteService.create(any())).thenReturn(cliente());
        when(clientes.findByEmail(EMAIL)).thenReturn(cliente());
        when(clientes.findById(CLIENTE_ID)).thenReturn(cliente());

        service.cadastrar(cliente());
        String segredo = segredoDoLink(emailEnviado());
        service.confirmar(segredo);
        assertThatThrownBy(() -> service.confirmar(segredo)).isInstanceOf(TokenInvalidoException.class);
        service.reenviar(EMAIL);

        assertThat(textoDosLogs())
                .contains("clienteId=" + CLIENTE_ID)
                .doesNotContain(EMAIL)
                .doesNotContain(segredo)
                .doesNotContain(TokenUsuario.hash(segredo));
    }

    /** Executa na hora e registra se o trecho corre dentro da "transacao". */
    static class ExecutorFalso implements ExecutorTransacional {
        boolean emTransacao;

        @Override
        public <T> T emTransacao(Supplier<T> operacao) {
            emTransacao = true;
            try {
                return operacao.get();
            } finally {
                emTransacao = false;
            }
        }
    }

    /** Repositorio de tokens em memoria, com ids sequenciais. */
    static class TokensEmMemoria implements TokenUsuarioRepository {
        final List<TokenUsuario> todos = new ArrayList<>();
        private long proximoId = 1;

        @Override
        public TokenUsuario salvar(TokenUsuario token) {
            if (token.getId() != null) {
                todos.removeIf(t -> t.getId().equals(token.getId()));
                todos.add(token);
                return token;
            }
            TokenUsuario salvo = new TokenUsuario(proximoId++, token.getClienteId(), token.getFinalidade(),
                    token.getTokenHash(), token.getCriadoEm(), token.getExpiraEm(), token.getUsadoEm());
            todos.add(salvo);
            return salvo;
        }

        @Override
        public Optional<TokenUsuario> findByHashParaAtualizar(String tokenHash) {
            return todos.stream().filter(t -> t.getTokenHash().equals(tokenHash)).findFirst().map(this::copia);
        }

        @Override
        public List<TokenUsuario> findNaoUsados(Long clienteId, FinalidadeToken finalidade) {
            return todos.stream().filter(t -> t.getClienteId().equals(clienteId) && t.getFinalidade() == finalidade
                    && t.getUsadoEm() == null).map(this::copia).toList();
        }

        @Override
        public Optional<TokenUsuario> findMaisRecente(Long clienteId, FinalidadeToken finalidade) {
            return todos.stream().filter(t -> t.getClienteId().equals(clienteId) && t.getFinalidade() == finalidade)
                    .max(Comparator.comparing(TokenUsuario::getCriadoEm)).map(this::copia);
        }

        TokenUsuario porHash(String hash) {
            return findByHashParaAtualizar(hash).orElseThrow();
        }

        private TokenUsuario copia(TokenUsuario t) {
            return new TokenUsuario(t.getId(), t.getClienteId(), t.getFinalidade(), t.getTokenHash(),
                    t.getCriadoEm(), t.getExpiraEm(), t.getUsadoEm());
        }
    }
}
