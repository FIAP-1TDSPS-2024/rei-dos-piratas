package br.com.fiap.rei_dos_piratas.application.service.impl;

import br.com.fiap.rei_dos_piratas.application.service.DevolucaoService;
import br.com.fiap.rei_dos_piratas.application.service.EventoExternoService;
import br.com.fiap.rei_dos_piratas.domain.Enum.OrigemEventoEnum;
import br.com.fiap.rei_dos_piratas.domain.entity.EventoExterno;
import br.com.fiap.rei_dos_piratas.application.service.PedidoService;
import br.com.fiap.rei_dos_piratas.domain.Enum.TipoEventoRastreio;
import br.com.fiap.rei_dos_piratas.domain.entity.Devolucao;
import br.com.fiap.rei_dos_piratas.domain.entity.EventoRastreio;
import br.com.fiap.rei_dos_piratas.domain.entity.Pedido;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Idempotência do evento de rastreio (EventoExterno) e roteamento para o pedido ou a devolução dona do envio.
 * Leitura do corpo fica no adaptador (EventoRastreioListenerTest, TradutorEventoRastreioTest).
 */
@org.junit.jupiter.api.extension.ExtendWith(org.springframework.boot.test.system.OutputCaptureExtension.class)
class RastreioServiceImplTest {

    private static final UUID ENVIO = UUID.fromString("123e4567-e89b-12d3-a456-426614174010");
    private static final EventoRastreio POSTADO = new EventoRastreio(TipoEventoRastreio.POSTADO, "order.posted", ENVIO,
            "posted", "ORD-1", "BR123", null, null);
    private static final String PAYLOAD = "{\"event\":\"order.posted\"}";
    private static final long ID_REGISTRO = 77L;

    private PedidoService pedidoService;
    private DevolucaoService devolucaoService;
    private br.com.fiap.rei_dos_piratas.application.service.EmailService emailService;
    private EventoExternoService eventoExternoService;
    private RastreioServiceImpl service;

    @BeforeEach
    void setUp() {
        pedidoService = mock(PedidoService.class);
        devolucaoService = mock(DevolucaoService.class);
        emailService = mock(br.com.fiap.rei_dos_piratas.application.service.EmailService.class);
        eventoExternoService = mock(EventoExternoService.class);
        service = new RastreioServiceImpl(pedidoService, devolucaoService, emailService, eventoExternoService);
        EventoExterno registro = new EventoExterno(ID_REGISTRO, OrigemEventoEnum.MELHOR_ENVIO, POSTADO.chaveIdempotencia(),
                "order.posted", LocalDateTime.now(), null, PAYLOAD, 1, null);
        when(eventoExternoService.iniciarProcessamento(any(), any(), any(), any())).thenReturn(Optional.of(registro));
        when(pedidoService.rastreioPedidoWebhook(any(), any()))
                .thenReturn(br.com.fiap.rei_dos_piratas.application.service.EfeitosRastreio.NENHUM);
        when(pedidoService.findByPedidoFrete(any())).thenReturn(Optional.empty());
        when(devolucaoService.findByPedidoFrete(any())).thenReturn(Optional.empty());
    }

    @Test
    void envioDePedidoDeveIrParaOPedido() {
        // Arrange
        Pedido pedido = new Pedido();
        when(pedidoService.findByPedidoFrete(ENVIO)).thenReturn(Optional.of(pedido));

        // Act
        service.processarEvento(POSTADO, PAYLOAD);

        // Assert
        verify(pedidoService).rastreioPedidoWebhook(pedido, POSTADO);
        verify(devolucaoService, never()).rastreioDevolucaoWebhook(any(), any());
    }

    @Test
    void envioDeDevolucaoDeveIrParaADevolucao() {
        // Arrange
        Devolucao devolucao = new Devolucao();
        when(devolucaoService.findByPedidoFrete(ENVIO)).thenReturn(Optional.of(devolucao));

        // Act
        service.processarEvento(POSTADO, PAYLOAD);

        // Assert
        verify(devolucaoService).rastreioDevolucaoWebhook(devolucao, POSTADO);
        verify(pedidoService, never()).rastreioPedidoWebhook(any(), any());
    }

    @Test
    void envioDesconhecidoNaoDeveAtualizarNada() {
        service.processarEvento(POSTADO, PAYLOAD);

        verify(pedidoService, never()).rastreioPedidoWebhook(any(), any());
        verify(devolucaoService, never()).rastreioDevolucaoWebhook(any(), any());
    }

    // ---- idempotência (EventoExterno) ----

    @Test
    void eventoNovoERegistradoComOrigemMelhorEnvioEConcluido() {
        // Arrange
        when(pedidoService.findByPedidoFrete(ENVIO)).thenReturn(Optional.of(new Pedido()));

        // Act
        service.processarEvento(POSTADO, PAYLOAD);

        // Assert
        verify(eventoExternoService).iniciarProcessamento(OrigemEventoEnum.MELHOR_ENVIO, POSTADO.chaveIdempotencia(),
                "order.posted", PAYLOAD);
        verify(eventoExternoService).concluir(ID_REGISTRO);
    }

    @Test
    void eventoDuplicadoNaoAtualizaOPedidoDeNovo() {
        // Arrange
        when(eventoExternoService.iniciarProcessamento(any(), any(), any(), any())).thenReturn(Optional.empty());
        when(pedidoService.findByPedidoFrete(ENVIO)).thenReturn(Optional.of(new Pedido()));

        // Act
        service.processarEvento(POSTADO, PAYLOAD);

        // Assert
        verify(pedidoService, never()).rastreioPedidoWebhook(any(), any());
        verify(devolucaoService, never()).rastreioDevolucaoWebhook(any(), any());
    }

    @Test
    void envioDesconhecidoEConcluidoSemErro() {
        org.assertj.core.api.Assertions.assertThatCode(() -> service.processarEvento(POSTADO, PAYLOAD))
                .doesNotThrowAnyException();

        verify(eventoExternoService).concluir(ID_REGISTRO);
        verify(eventoExternoService, never()).falhar(any());
    }

    @Test
    void falhaNoProcessamentoMarcaOEventoEPropagaParaAFilaReentregar() {
        // Arrange
        Pedido pedido = new Pedido();
        when(pedidoService.findByPedidoFrete(ENVIO)).thenReturn(Optional.of(pedido));
        when(pedidoService.rastreioPedidoWebhook(pedido, POSTADO)).thenThrow(new IllegalStateException("banco fora"));

        // Act + Assert
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> service.processarEvento(POSTADO, PAYLOAD))
                .isInstanceOf(IllegalStateException.class);
        verify(eventoExternoService).falhar(ID_REGISTRO);
        verify(eventoExternoService, never()).concluir(any());
    }

    @Test
    void eventoNuloEIgnorado() {
        org.assertj.core.api.Assertions.assertThatCode(() -> service.processarEvento(null, PAYLOAD))
                .doesNotThrowAnyException();

        verifyNoInteractions(eventoExternoService, pedidoService, devolucaoService);
    }

    // ---- e-mails de rastreio ----

    private Pedido pedidoComEmailDeRastreio(br.com.fiap.rei_dos_piratas.domain.entity.SolicitacaoEmail email) {
        Pedido pedido = new Pedido();
        pedido.setId(1L);
        when(pedidoService.findByPedidoFrete(ENVIO)).thenReturn(Optional.of(pedido));
        when(pedidoService.rastreioPedidoWebhook(pedido, POSTADO))
                .thenReturn(new br.com.fiap.rei_dos_piratas.application.service.EfeitosRastreio(email));
        return pedido;
    }

    private br.com.fiap.rei_dos_piratas.domain.entity.SolicitacaoEmail emailDeAcompanhamento() {
        br.com.fiap.rei_dos_piratas.domain.entity.Cliente cliente = new br.com.fiap.rei_dos_piratas.domain.entity.Cliente();
        cliente.setId(7L);
        cliente.setNomeCompleto("Cliente do Rastreio");
        cliente.setEmail("cliente.rastreio@example.com");
        return new br.com.fiap.rei_dos_piratas.domain.entity.SolicitacaoEmail(cliente,
                br.com.fiap.rei_dos_piratas.domain.Enum.TipoEmailEnum.ACOMPANHAMENTO_PEDIDO, "Pedido nº 1 enviado",
                java.util.Map.of("numeroPedido", 1L), 1L, java.util.List.of());
    }

    @Test
    void eventoQueMudaOPedidoEnviaOEmailDevolvidoPeloPedido() {
        var email = emailDeAcompanhamento();
        pedidoComEmailDeRastreio(email);

        service.processarEvento(POSTADO, PAYLOAD);

        verify(emailService).enviar(email);
    }

    @Test
    void eventoSemEmailNaoEnviaNada() {
        when(pedidoService.findByPedidoFrete(ENVIO)).thenReturn(Optional.of(new Pedido()));

        service.processarEvento(POSTADO, PAYLOAD);

        verify(emailService, never()).enviar(any());
    }

    @Test
    void falhaNoEnvioNaoLancaExcecao() {
        pedidoComEmailDeRastreio(emailDeAcompanhamento());
        when(emailService.enviar(any())).thenThrow(
                new br.com.fiap.rei_dos_piratas.domain.exceptions.EnvioEmailException("SMTP indisponível"));

        org.assertj.core.api.Assertions.assertThatCode(() -> service.processarEvento(POSTADO, PAYLOAD)).doesNotThrowAnyException();
    }

    @Test
    void falhaNoEnvioDoEmailNaoMarcaOEventoComoFalha() {
        pedidoComEmailDeRastreio(emailDeAcompanhamento());
        when(emailService.enviar(any())).thenThrow(
                new br.com.fiap.rei_dos_piratas.domain.exceptions.EnvioEmailException("SMTP indisponível"));

        service.processarEvento(POSTADO, PAYLOAD);

        verify(eventoExternoService).concluir(ID_REGISTRO);
        verify(eventoExternoService, never()).falhar(any());
    }

    @Test
    void logDoEmailDeRastreioNaoExpoeDadosDoCliente(org.springframework.boot.test.system.CapturedOutput saida) {
        pedidoComEmailDeRastreio(emailDeAcompanhamento());
        when(emailService.enviar(any())).thenThrow(
                new br.com.fiap.rei_dos_piratas.domain.exceptions.EnvioEmailException("SMTP indisponível"));

        service.processarEvento(POSTADO, PAYLOAD);

        org.assertj.core.api.Assertions.assertThat(saida.getOut()).contains("[EMAIL-RASTREIO]")
                .doesNotContain("cliente.rastreio@example.com")
                .doesNotContain("Cliente do Rastreio");
    }

    @Test
    void eventoDeDevolucaoNaoEnviaEmail() {
        when(devolucaoService.findByPedidoFrete(ENVIO)).thenReturn(Optional.of(new Devolucao()));

        service.processarEvento(POSTADO, PAYLOAD);

        verify(emailService, never()).enviar(any());
    }
}
