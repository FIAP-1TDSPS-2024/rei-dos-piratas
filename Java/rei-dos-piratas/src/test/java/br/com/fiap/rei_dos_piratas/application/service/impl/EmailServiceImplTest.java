package br.com.fiap.rei_dos_piratas.application.service.impl;

import br.com.fiap.rei_dos_piratas.domain.Enum.SexoEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.TipoEmailEnum;
import br.com.fiap.rei_dos_piratas.domain.entity.Cliente;
import br.com.fiap.rei_dos_piratas.domain.entity.Email;
import br.com.fiap.rei_dos_piratas.domain.entity.SolicitacaoEmail;
import br.com.fiap.rei_dos_piratas.domain.exceptions.EnvioEmailException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.ValidacaoException;
import br.com.fiap.rei_dos_piratas.domain.gateway.AnexoEmail;
import br.com.fiap.rei_dos_piratas.domain.gateway.ExecutorTransacional;
import br.com.fiap.rei_dos_piratas.domain.gateway.GatewayEmail;
import br.com.fiap.rei_dos_piratas.domain.gateway.MensagemEmail;
import br.com.fiap.rei_dos_piratas.domain.gateway.RenderizadorEmail;
import br.com.fiap.rei_dos_piratas.domain.repository.EmailRepository;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EmailServiceImplTest {

    private static final ZoneId SAO_PAULO = ZoneId.of("America/Sao_Paulo");
    private static final LocalDateTime AGORA = LocalDateTime.of(2026, 12, 7, 23, 30);
    private static final String HTML = "<html><body>Pedido confirmado</body></html>";

    /** Executa na hora e registra se o trecho está dentro de uma transação. */
    static class ExecutorTransacionalFalso implements ExecutorTransacional {
        boolean dentroDeTransacao;

        @Override
        public <T> T emTransacao(Supplier<T> operacao) {
            dentroDeTransacao = true;
            try {
                return operacao.get();
            } finally {
                dentroDeTransacao = false;
            }
        }
    }

    /** Repositório em memória: guarda cópias, como o banco. */
    static class EmailRepositoryEmMemoria implements EmailRepository {
        final Map<Long, Email> gravados = new HashMap<>();
        long proximoId = 1;

        @Override
        public Email salvar(Email email) {
            Long id = email.getId() == null ? proximoId++ : email.getId();
            Email copia = new Email(id, email.getDestinatario(), email.getEnderecoDestino(), email.getTipo(),
                    email.getAssunto(), email.getTexto(), email.isAnexo(), email.getPedidoId(), email.getDataEnvio());
            gravados.put(id, copia);
            return findById(id);
        }

        @Override
        public Email findById(Long id) {
            Email email = gravados.get(id);
            if (email == null) {
                throw new NoSuchElementException();
            }
            return new Email(email.getId(), email.getDestinatario(), email.getEnderecoDestino(), email.getTipo(),
                    email.getAssunto(), email.getTexto(), email.isAnexo(), email.getPedidoId(), email.getDataEnvio());
        }
    }

    /** Provedor falso: guarda as mensagens e o estado da transação no momento do envio. */
    static class GatewayEmailFalso implements GatewayEmail {
        final List<MensagemEmail> enviadas = new ArrayList<>();
        final ExecutorTransacionalFalso executor;
        boolean enviouDentroDeTransacao;
        RuntimeException falha;

        GatewayEmailFalso(ExecutorTransacionalFalso executor) {
            this.executor = executor;
        }

        @Override
        public void enviar(MensagemEmail mensagem) {
            enviouDentroDeTransacao = executor.dentroDeTransacao;
            if (falha != null) {
                throw falha;
            }
            enviadas.add(mensagem);
        }
    }

    /** Renderizador falso: devolve o HTML fixo e guarda o que recebeu. */
    static class RenderizadorFalso implements RenderizadorEmail {
        TipoEmailEnum tipo;
        Map<String, Object> variaveis;

        @Override
        public String renderizar(TipoEmailEnum tipo, Map<String, Object> variaveis) {
            this.tipo = tipo;
            this.variaveis = variaveis;
            return HTML;
        }
    }

    private static ValidatorFactory factory;
    private ExecutorTransacionalFalso executor;
    private EmailRepositoryEmMemoria repository;
    private GatewayEmailFalso gateway;
    private RenderizadorFalso renderizador;
    private EmailServiceImpl service;

    private final Logger logger = (Logger) LoggerFactory.getLogger(EmailServiceImpl.class);
    private final ListAppender<ILoggingEvent> logs = new ListAppender<>();

    @BeforeEach
    void setUp() {
        factory = Validation.buildDefaultValidatorFactory();
        executor = new ExecutorTransacionalFalso();
        repository = new EmailRepositoryEmMemoria();
        gateway = new GatewayEmailFalso(executor);
        renderizador = new RenderizadorFalso();
        Clock relogio = Clock.fixed(ZonedDateTime.of(AGORA, SAO_PAULO).toInstant(), SAO_PAULO);
        service = new EmailServiceImpl(repository, gateway, renderizador, executor, factory.getValidator(), relogio);
        logs.start();
        logger.addAppender(logs);
    }

    @AfterEach
    void tearDown() {
        logger.detachAppender(logs);
        factory.close();
    }

    private Cliente cliente() {
        Cliente cliente = new Cliente("luffy", "Monkey D. Luffy", "luffy@exemplo.com", "senha-forte",
                LocalDate.of(2000, 5, 5), SexoEnum.M, "52998224725", "11999999999");
        cliente.setId(7L);
        return cliente;
    }

    private SolicitacaoEmail confirmacaoPedido() {
        return new SolicitacaoEmail(cliente(), TipoEmailEnum.CONFIRMACAO_PEDIDO, "Pedido 10 confirmado",
                Map.of("numeroPedido", 10L), 10L, List.of());
    }

    @Test
    void enviarGravaEnviaERegistraADataDoEnvio() {
        Email enviado = service.enviar(confirmacaoPedido());

        assertThat(enviado.getId()).isNotNull();
        assertThat(enviado.getDataEnvio()).isEqualTo(AGORA);
        assertThat(repository.findById(enviado.getId()).getDataEnvio()).isEqualTo(AGORA);
        assertThat(gateway.enviadas).hasSize(1);
        MensagemEmail mensagem = gateway.enviadas.get(0);
        assertThat(mensagem.destino()).isEqualTo("luffy@exemplo.com");
        assertThat(mensagem.assunto()).isEqualTo("Pedido 10 confirmado");
        assertThat(mensagem.html()).isEqualTo(HTML);
    }

    @Test
    void htmlDoModeloViraOTextoGravado() {
        Email enviado = service.enviar(confirmacaoPedido());

        Email gravado = repository.findById(enviado.getId());
        assertThat(gravado.getTexto()).isEqualTo(HTML);
        assertThat(gravado.getTipo()).isEqualTo(TipoEmailEnum.CONFIRMACAO_PEDIDO);
        assertThat(gravado.getPedidoId()).isEqualTo(10L);
        assertThat(gravado.isAnexo()).isFalse();
    }

    @Test
    void modeloRecebeAsVariaveisEONomeDoDestinatario() {
        service.enviar(confirmacaoPedido());

        assertThat(renderizador.tipo).isEqualTo(TipoEmailEnum.CONFIRMACAO_PEDIDO);
        assertThat(renderizador.variaveis)
                .containsEntry("numeroPedido", 10L)
                .containsEntry("nome", "Monkey D. Luffy");
    }

    @Test
    void chamadaAoProvedorFicaForaDaTransacao() {
        service.enviar(confirmacaoPedido());

        assertThat(gateway.enviouDentroDeTransacao).isFalse();
    }

    @Test
    void falhaNoProvedorDeixaOEmailGravadoSemDataDeEnvioEPropagaAExcecao() {
        gateway.falha = new EnvioEmailException("SMTP indisponível");

        assertThatThrownBy(() -> service.enviar(confirmacaoPedido())).isInstanceOf(EnvioEmailException.class);

        assertThat(repository.gravados).hasSize(1);
        assertThat(repository.gravados.values()).allSatisfy(email -> assertThat(email.foiEnviado()).isFalse());
    }

    @Test
    void anexosVaoParaOProvedorEMarcamOEmail() {
        AnexoEmail danfe = new AnexoEmail("danfe.pdf", "application/pdf", new byte[]{1, 2, 3});
        SolicitacaoEmail solicitacao = new SolicitacaoEmail(cliente(), TipoEmailEnum.NOTA_FISCAL, "Sua nota fiscal",
                Map.of(), 10L, List.of(danfe));

        Email enviado = service.enviar(solicitacao);

        assertThat(enviado.isAnexo()).isTrue();
        assertThat(gateway.enviadas.get(0).anexos()).containsExactly(danfe);
    }

    @Test
    void emailInvalidoNaoEGravadoNemEnviado() {
        SolicitacaoEmail semAssunto = new SolicitacaoEmail(cliente(), TipoEmailEnum.CONFIRMACAO_PEDIDO, " ", Map.of());

        assertThatThrownBy(() -> service.enviar(semAssunto)).isInstanceOf(ValidacaoException.class);

        assertThat(repository.gravados).isEmpty();
        assertThat(gateway.enviadas).isEmpty();
    }

    @Test
    void emailSemDestinatarioNaoEGravadoNemEnviado() {
        SolicitacaoEmail semDestinatario = new SolicitacaoEmail(null, TipoEmailEnum.CONFIRMACAO_EMAIL, "Confirme", Map.of());

        assertThatThrownBy(() -> service.enviar(semDestinatario)).isInstanceOf(ValidacaoException.class);

        assertThat(repository.gravados).isEmpty();
        assertThat(gateway.enviadas).isEmpty();
    }

    @Test
    void logNaoExpoeOEnderecoNemOConteudo() {
        service.enviar(confirmacaoPedido());
        gateway.falha = new EnvioEmailException("SMTP indisponível");
        assertThatThrownBy(() -> service.enviar(confirmacaoPedido())).isInstanceOf(EnvioEmailException.class);

        assertThat(logs.list).isNotEmpty();
        assertThat(logs.list).extracting(ILoggingEvent::getFormattedMessage)
                .noneMatch(m -> m.contains("luffy@exemplo.com") || m.contains("Luffy") || m.contains("Pedido confirmado"));
    }
}
