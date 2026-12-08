package br.com.fiap.rei_dos_piratas.application.service.impl;

import br.com.fiap.rei_dos_piratas.application.service.AutenticacaoService;
import br.com.fiap.rei_dos_piratas.application.service.LoginExternoService;
import br.com.fiap.rei_dos_piratas.application.service.RefreshTokenService;
import br.com.fiap.rei_dos_piratas.application.service.SenhaService;
import br.com.fiap.rei_dos_piratas.application.service.TokenAcessoService;
import br.com.fiap.rei_dos_piratas.domain.Enum.EtapaLoginExterno;
import br.com.fiap.rei_dos_piratas.domain.Enum.ProvedorIdentidade;
import br.com.fiap.rei_dos_piratas.domain.Enum.SexoEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.TipoConta;
import br.com.fiap.rei_dos_piratas.domain.entity.*;
import br.com.fiap.rei_dos_piratas.domain.exceptions.CredenciaisInvalidasException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.LoginExternoPendenteInvalidoException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.ValidacaoException;
import br.com.fiap.rei_dos_piratas.domain.repository.ClienteRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.ContaRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.LoginExternoPendenteRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.SessaoRepository;
import br.com.fiap.rei_dos_piratas.infrastructure.security.RefreshTokenServiceImpl;
import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.slf4j.LoggerFactory;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.*;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class LoginExternoServiceImplTest {

    /** Repositorio em memoria: deixa o teste seguir o token de ponta a ponta. */
    static class PendentesEmMemoria implements LoginExternoPendenteRepository {
        final Map<UUID, LoginExternoPendente> dados = new HashMap<>();

        public void salvar(LoginExternoPendente pendente) {
            dados.values().removeIf(p -> p.getIdentidade().provedor() == pendente.getIdentidade().provedor()
                    && p.getIdentidade().sujeito().equals(pendente.getIdentidade().sujeito()));
            dados.put(pendente.getId(), pendente);
        }

        public Optional<LoginExternoPendente> findByTokenHashParaAtualizar(String tokenHash) {
            return dados.values().stream().filter(p -> p.getTokenHash().equals(tokenHash)).findFirst();
        }

        public void remover(UUID id) {
            dados.remove(id);
        }
    }

    private final Instant agora = Instant.parse("2026-12-03T12:00:00Z");
    private final Clock clock = Clock.fixed(agora, ZoneOffset.UTC);
    private final ContaRepository contas = mock(ContaRepository.class);
    private final ClienteRepository clientes = mock(ClienteRepository.class);
    private final PendentesEmMemoria pendentes = new PendentesEmMemoria();
    private final AutenticacaoService autenticacao = mock(AutenticacaoService.class);
    private final SenhaService senhas = mock(SenhaService.class);
    private final TokenAcessoService tokens = mock(TokenAcessoService.class);
    private final SessaoRepository sessoes = mock(SessaoRepository.class);
    private final RefreshTokenService refresh = new RefreshTokenServiceImpl();
    private final LoginExternoServiceImpl service = new LoginExternoServiceImpl(contas, clientes, pendentes,
            autenticacao, senhas, tokens, sessoes, refresh, clock);

    private final Logger logger = (Logger) LoggerFactory.getLogger(LoginExternoServiceImpl.class);
    private final ListAppender<ILoggingEvent> logs = new ListAppender<>();

    @BeforeEach
    void capturarLogs() {
        logs.start();
        logger.addAppender(logs);
        when(tokens.emitir(any(), any())).thenReturn("jwt");
    }

    @AfterEach
    void liberarLogs() {
        logger.detachAppender(logs);
        logs.stop();
    }

    private String mensagens() {
        return logs.list.stream().map(ILoggingEvent::getFormattedMessage).collect(Collectors.joining("\n"));
    }

    private IdentidadeExterna google(boolean emailVerificado) {
        return new IdentidadeExterna(ProvedorIdentidade.GOOGLE, "sub-luffy", "luffy@gmail.com", emailVerificado,
                "Monkey D. Luffy");
    }

    private Cliente clienteAtivo(Long id, String senha) {
        Cliente cliente = new Cliente(id, "luffy", "Monkey D. Luffy", "luffy@gmail.com", senha, true,
                LocalDate.of(2026, 1, 1), null, LocalDate.of(2000, 5, 5), SexoEnum.M, "52998224725",
                "11999999999", new Carrinho());
        return cliente;
    }

    private Conta contaCliente(Cliente cliente) {
        return new Conta(new IdentidadeConta(TipoConta.CLIENTE, cliente.getId()), cliente);
    }

    private Cliente dadosDoFormulario() {
        return new Cliente("luffy_google", "Monkey D. Luffy", "outro@email.com", "ignorada",
                LocalDate.of(2000, 5, 5), SexoEnum.M, "52998224725", "11999999999");
    }

    private String tokenPendente(EtapaLoginExterno etapa) {
        var resultado = (LoginExternoService.Pendente) service.entrar(google(true));
        assertThat(resultado.etapa()).isEqualTo(etapa);
        return resultado.token();
    }

    // ---- entrar ----

    @Test
    void vinculoExistenteAbreSessaoSemCriarPendente() {
        Cliente cliente = clienteAtivo(7L, null);
        cliente.vincular(google(true));
        when(contas.findByLoginExterno(new VinculoLoginExterno(ProvedorIdentidade.GOOGLE, "sub-luffy")))
                .thenReturn(Optional.of(contaCliente(cliente)));

        var resultado = service.entrar(google(true));

        assertThat(resultado).isInstanceOf(LoginExternoService.Autenticado.class);
        var sessao = ((LoginExternoService.Autenticado) resultado).sessao();
        assertThat(sessao.token()).isEqualTo("jwt");
        assertThat(sessao.conta().identidade()).isEqualTo(new IdentidadeConta(TipoConta.CLIENTE, 7L));
        var captor = ArgumentCaptor.forClass(Sessao.class);
        verify(sessoes).salvar(captor.capture());
        assertThat(captor.getValue().getRefreshHash()).isEqualTo(refresh.hash(sessao.refreshToken()));
        assertThat(pendentes.dados).isEmpty();
        assertThat(mensagens()).contains("usuarioId=7").doesNotContain("luffy@gmail.com", "sub-luffy");
    }

    @Test
    void vinculoDeContaInativaERecusado() {
        Cliente cliente = clienteAtivo(7L, null);
        cliente.setUsuarioAtivo(false);
        when(contas.findByLoginExterno(any())).thenReturn(Optional.of(contaCliente(cliente)));

        assertThatThrownBy(() -> service.entrar(google(true))).isInstanceOf(CredenciaisInvalidasException.class);
        verifyNoInteractions(sessoes, tokens);
    }

    @Test
    void emailNaoVerificadoERecusadoSemCriarPendente() {
        assertThatThrownBy(() -> service.entrar(google(false))).isInstanceOf(CredenciaisInvalidasException.class);

        assertThat(pendentes.dados).isEmpty();
        verifyNoInteractions(sessoes);
    }

    @Test
    void emailNovoCriaPendenteDeCadastroSemCriarCliente() {
        when(contas.findByLoginExterno(any())).thenReturn(Optional.empty());
        when(contas.findByEmail("luffy@gmail.com")).thenReturn(Optional.empty());

        var resultado = (LoginExternoService.Pendente) service.entrar(google(true));

        assertThat(resultado.etapa()).isEqualTo(EtapaLoginExterno.COMPLETAR_CADASTRO);
        assertThat(resultado.expiraEm()).isEqualTo(agora.plus(LoginExternoPendente.VALIDADE));
        LoginExternoPendente gravado = pendentes.dados.values().iterator().next();
        assertThat(gravado.getTokenHash()).isEqualTo(refresh.hash(resultado.token())).isNotEqualTo(resultado.token());
        verifyNoInteractions(autenticacao, clientes, sessoes);
        assertThat(mensagens()).doesNotContain("luffy@gmail.com", "sub-luffy", resultado.token());
    }

    @Test
    void emailDeClienteLocalPedeConfirmacaoDoVinculoSemVincular() {
        when(contas.findByLoginExterno(any())).thenReturn(Optional.empty());
        when(contas.findByEmail("luffy@gmail.com")).thenReturn(Optional.of(contaCliente(clienteAtivo(7L, "hash"))));

        var resultado = service.entrar(google(true));

        assertThat(resultado).isInstanceOf(LoginExternoService.Pendente.class);
        assertThat(((LoginExternoService.Pendente) resultado).etapa()).isEqualTo(EtapaLoginExterno.CONFIRMAR_VINCULO);
        verify(clientes, never()).update(any());
        verifyNoInteractions(sessoes);
    }

    @Test
    void emailDeFuncionarioERecusado() {
        Funcionario funcionario = new Funcionario();
        funcionario.setId(3L);
        when(contas.findByLoginExterno(any())).thenReturn(Optional.empty());
        when(contas.findByEmail("luffy@gmail.com"))
                .thenReturn(Optional.of(new Conta(new IdentidadeConta(TipoConta.FUNCIONARIO, 3L), funcionario)));

        assertThatThrownBy(() -> service.entrar(google(true))).isInstanceOf(CredenciaisInvalidasException.class);
        assertThat(pendentes.dados).isEmpty();
    }

    @Test
    void clienteJaVinculadoAOutraContaGoogleERecusado() {
        Cliente cliente = clienteAtivo(7L, "hash");
        cliente.vincular(new IdentidadeExterna(ProvedorIdentidade.GOOGLE, "outro-sub", "luffy@gmail.com", true, "L"));
        when(contas.findByLoginExterno(any())).thenReturn(Optional.empty());
        when(contas.findByEmail("luffy@gmail.com")).thenReturn(Optional.of(contaCliente(cliente)));

        assertThatThrownBy(() -> service.entrar(google(true))).isInstanceOf(CredenciaisInvalidasException.class);
        assertThat(pendentes.dados).isEmpty();
    }

    // ---- consultarPendente ----

    @Test
    void consultarPendenteDevolveDadosDoProvedorSemConsumirOToken() {
        when(contas.findByLoginExterno(any())).thenReturn(Optional.empty());
        when(contas.findByEmail(any())).thenReturn(Optional.empty());
        String token = tokenPendente(EtapaLoginExterno.COMPLETAR_CADASTRO);

        var identidade = service.consultarPendente(token, EtapaLoginExterno.COMPLETAR_CADASTRO);

        assertThat(identidade.email()).isEqualTo("luffy@gmail.com");
        assertThat(identidade.nome()).isEqualTo("Monkey D. Luffy");
        assertThat(pendentes.dados).hasSize(1);
    }

    @Test
    void consultarPendenteComTokenDesconhecidoERecusado() {
        assertThatThrownBy(() -> service.consultarPendente("token-inventado", EtapaLoginExterno.COMPLETAR_CADASTRO))
                .isInstanceOf(LoginExternoPendenteInvalidoException.class);
        assertThatThrownBy(() -> service.consultarPendente(null, EtapaLoginExterno.COMPLETAR_CADASTRO))
                .isInstanceOf(LoginExternoPendenteInvalidoException.class);
    }

    // ---- concluirCadastro ----

    @Test
    void concluirCadastroCriaClienteComEmailDoProvedorSemSenhaEComVinculo() {
        when(contas.findByLoginExterno(any())).thenReturn(Optional.empty());
        when(contas.findByEmail(any())).thenReturn(Optional.empty());
        String token = tokenPendente(EtapaLoginExterno.COMPLETAR_CADASTRO);
        var sessao = new AutenticacaoService.Resultado("jwt", null, "refresh", agora);
        when(autenticacao.cadastrar(any())).thenReturn(sessao);

        var resultado = service.concluirCadastro(token, dadosDoFormulario());

        assertThat(resultado).isSameAs(sessao);
        var captor = ArgumentCaptor.forClass(Cliente.class);
        verify(autenticacao).cadastrar(captor.capture());
        Cliente criado = captor.getValue();
        assertThat(criado.getEmail()).isEqualTo("luffy@gmail.com");
        assertThat(criado.getSenha()).isNull();
        assertThat(criado.getVinculos()).containsExactly(new VinculoLoginExterno(ProvedorIdentidade.GOOGLE, "sub-luffy"));
        assertThat(criado.getUsername()).isEqualTo("luffy_google");
        assertThat(criado.getCpf()).isEqualTo("52998224725");
        assertThat(pendentes.dados).isEmpty();
    }

    @Test
    void concluirCadastroCriaClienteComEmailJaConfirmadoPeloGoogle() {
        when(contas.findByLoginExterno(any())).thenReturn(Optional.empty());
        when(contas.findByEmail(any())).thenReturn(Optional.empty());
        String token = tokenPendente(EtapaLoginExterno.COMPLETAR_CADASTRO);

        service.concluirCadastro(token, dadosDoFormulario());

        var captor = ArgumentCaptor.forClass(Cliente.class);
        verify(autenticacao).cadastrar(captor.capture());
        assertThat(captor.getValue().emailConfirmado()).isTrue();
        assertThat(captor.getValue().getEmailConfirmadoEm()).isEqualTo(agora);
    }

    @Test
    void concluirCadastroDuasVezesComOMesmoTokenERecusado() {
        when(contas.findByLoginExterno(any())).thenReturn(Optional.empty());
        when(contas.findByEmail(any())).thenReturn(Optional.empty());
        String token = tokenPendente(EtapaLoginExterno.COMPLETAR_CADASTRO);
        service.concluirCadastro(token, dadosDoFormulario());

        assertThatThrownBy(() -> service.concluirCadastro(token, dadosDoFormulario()))
                .isInstanceOf(LoginExternoPendenteInvalidoException.class);
        verify(autenticacao, times(1)).cadastrar(any());
    }

    @Test
    void concluirCadastroComTokenExpiradoERecusado() {
        LoginExternoPendente expirado = LoginExternoPendente.iniciar(EtapaLoginExterno.COMPLETAR_CADASTRO,
                google(true), refresh.hash("token-velho"), agora.minus(LoginExternoPendente.VALIDADE));
        pendentes.salvar(expirado);

        assertThatThrownBy(() -> service.concluirCadastro("token-velho", dadosDoFormulario()))
                .isInstanceOf(LoginExternoPendenteInvalidoException.class);
        verifyNoInteractions(autenticacao);
    }

    @Test
    void concluirCadastroComTokenDeVinculoERecusado() {
        when(contas.findByLoginExterno(any())).thenReturn(Optional.empty());
        when(contas.findByEmail("luffy@gmail.com")).thenReturn(Optional.of(contaCliente(clienteAtivo(7L, "hash"))));
        String token = tokenPendente(EtapaLoginExterno.CONFIRMAR_VINCULO);

        assertThatThrownBy(() -> service.concluirCadastro(token, dadosDoFormulario()))
                .isInstanceOf(LoginExternoPendenteInvalidoException.class);
        verifyNoInteractions(autenticacao);
    }

    @Test
    void cadastroComDadosInvalidosMantemOPendenteParaCorrecao() {
        when(contas.findByLoginExterno(any())).thenReturn(Optional.empty());
        when(contas.findByEmail(any())).thenReturn(Optional.empty());
        String token = tokenPendente(EtapaLoginExterno.COMPLETAR_CADASTRO);
        when(autenticacao.cadastrar(any())).thenThrow(new ValidacaoException(Map.of("cpf", "Insira um CPF válido")));

        assertThatThrownBy(() -> service.concluirCadastro(token, dadosDoFormulario()))
                .isInstanceOf(ValidacaoException.class);
        assertThat(pendentes.dados).hasSize(1);
    }

    // ---- confirmarVinculo ----

    @Test
    void confirmarVinculoComSenhaCorretaVinculaEAbreSessao() {
        Cliente cliente = clienteAtivo(7L, "hash");
        when(contas.findByLoginExterno(any())).thenReturn(Optional.empty());
        when(contas.findByEmail("luffy@gmail.com")).thenReturn(Optional.of(contaCliente(cliente)));
        when(senhas.matches("senha-certa", "hash")).thenReturn(true);
        String token = tokenPendente(EtapaLoginExterno.CONFIRMAR_VINCULO);

        var resultado = service.confirmarVinculo(token, "senha-certa");

        assertThat(resultado.conta().identidade()).isEqualTo(new IdentidadeConta(TipoConta.CLIENTE, 7L));
        var captor = ArgumentCaptor.forClass(Cliente.class);
        verify(clientes).update(captor.capture());
        assertThat(captor.getValue().getVinculos())
                .containsExactly(new VinculoLoginExterno(ProvedorIdentidade.GOOGLE, "sub-luffy"));
        verify(sessoes).salvar(any());
        assertThat(pendentes.dados).isEmpty();
        assertThat(mensagens()).doesNotContain("senha-certa", "luffy@gmail.com", "sub-luffy");
    }

    @Test
    void confirmarVinculoConfirmaOEmailVerificadoPeloGoogle() {
        Cliente pendente = clienteAtivo(7L, "hash");
        when(contas.findByLoginExterno(any())).thenReturn(Optional.empty());
        when(contas.findByEmail("luffy@gmail.com")).thenReturn(Optional.of(contaCliente(pendente)));
        when(senhas.matches("senha-certa", "hash")).thenReturn(true);
        String token = tokenPendente(EtapaLoginExterno.CONFIRMAR_VINCULO);

        service.confirmarVinculo(token, "senha-certa");

        var captor = ArgumentCaptor.forClass(Cliente.class);
        verify(clientes).update(captor.capture());
        assertThat(captor.getValue().getEmailConfirmadoEm()).isEqualTo(agora);
    }

    @Test
    void confirmarVinculoComSenhaErradaNaoVinculaEMantemOPendente() {
        when(contas.findByLoginExterno(any())).thenReturn(Optional.empty());
        when(contas.findByEmail("luffy@gmail.com")).thenReturn(Optional.of(contaCliente(clienteAtivo(7L, "hash"))));
        when(senhas.matches("errada", "hash")).thenReturn(false);
        String token = tokenPendente(EtapaLoginExterno.CONFIRMAR_VINCULO);

        assertThatThrownBy(() -> service.confirmarVinculo(token, "errada"))
                .isInstanceOf(CredenciaisInvalidasException.class);
        verify(clientes, never()).update(any());
        verifyNoInteractions(sessoes);
        assertThat(pendentes.dados).hasSize(1);
    }

    @Test
    void confirmarVinculoComTokenDeCadastroERecusado() {
        when(contas.findByLoginExterno(any())).thenReturn(Optional.empty());
        when(contas.findByEmail(any())).thenReturn(Optional.empty());
        String token = tokenPendente(EtapaLoginExterno.COMPLETAR_CADASTRO);

        assertThatThrownBy(() -> service.confirmarVinculo(token, "senha"))
                .isInstanceOf(LoginExternoPendenteInvalidoException.class);
        verifyNoInteractions(sessoes);
    }
}
