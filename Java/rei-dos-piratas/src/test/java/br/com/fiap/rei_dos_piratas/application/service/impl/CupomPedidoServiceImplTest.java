package br.com.fiap.rei_dos_piratas.application.service.impl;

import br.com.fiap.rei_dos_piratas.domain.Enum.AlvoDescontoEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.TipoDescontoEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.TipoPagamentoEnum;
import br.com.fiap.rei_dos_piratas.domain.entity.*;
import br.com.fiap.rei_dos_piratas.domain.entity.cupom.*;
import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import br.com.fiap.rei_dos_piratas.domain.repository.CupomRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.PedidoRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.UsoCupomRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

class CupomPedidoServiceImplTest {

    private static final Instant AGORA = Instant.parse("2026-12-16T15:00:00Z");

    private CupomRepository cupons;
    private UsoCupomRepository usos;
    private PedidoRepository pedidos;
    private CupomPedidoServiceImpl service;

    @BeforeEach
    void setUp() {
        cupons = mock(CupomRepository.class);
        usos = mock(UsoCupomRepository.class);
        pedidos = mock(PedidoRepository.class);
        service = new CupomPedidoServiceImpl(cupons, usos, pedidos, Clock.fixed(AGORA, ZoneOffset.UTC));
        when(cupons.findByCodigo(any())).thenReturn(Optional.empty());
        when(cupons.reservarUso(anyLong())).thenReturn(true);
    }

    private static Cupom.CupomBuilder cupom() {
        return Cupom.builder().id(7L).codigo("NATAL").alvo(AlvoDescontoEnum.ITENS)
                .tipoDesconto(TipoDescontoEnum.PERCENTUAL).valor(new BigDecimal("10"))
                .validoDe(AGORA.minus(Duration.ofDays(1))).validoAte(AGORA.plus(Duration.ofDays(1)))
                .ativo(true).funcionarioId(1L).criadoEm(AGORA.minus(Duration.ofDays(2)));
    }

    private static GrupoRegraCupom grupo(CampoRegraCupom campo, OperadorRegraCupom operador, String valor) {
        return new GrupoRegraCupom(null, 1, List.of(RegraCupom.comValor(campo, operador, valor)));
    }

    private static Pedido pedido(String codigo) {
        Cliente cliente = new Cliente();
        cliente.setId(30L);
        cliente.setDataNascimento(LocalDate.of(1990, 12, 3));
        cliente.setDataCadastro(LocalDate.of(2026, 1, 10));
        Estado estado = new Estado();
        estado.setSigla("SP");
        Cidade cidade = new Cidade();
        cidade.setEstado(estado);
        Endereco endereco = new Endereco();
        endereco.setCidade(cidade);
        Pedido pedido = new Pedido(cliente, endereco, new ArrayList<>(List.of(
                new ItemProdutoPedido(1L, new Produto(), 2, new BigDecimal("50.00")),
                new ItemProdutoPedido(2L, new Produto(), 1, new BigDecimal("100.00")))), 3L, TipoPagamentoEnum.PIX);
        pedido.setValorFrete(new BigDecimal("20.00"));
        pedido.setCodigoCupom(codigo);
        return pedido;
    }

    // ---- aplicar ----

    @Test
    void semCodigoOPedidoFicaSemDescontoESemConsulta() {
        Pedido pedido = pedido(null);

        service.aplicar(pedido);

        assertThat(pedido.getCupomId()).isNull();
        assertThat(pedido.getDescontoItens()).isEqualByComparingTo("0");
        verifyNoInteractions(cupons);
    }

    @Test
    void codigoEmBrancoContaComoSemCupom() {
        Pedido pedido = pedido("  ");

        service.aplicar(pedido);

        assertThat(pedido.getCodigoCupom()).isNull();
        verifyNoInteractions(cupons);
    }

    @Test
    void codigoInexistenteERecusado() {
        assertThatThrownBy(() -> service.aplicar(pedido("NADA")))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage("Cupom não encontrado.");
    }

    @Test
    void aplicaODescontoNosItensProcurandoPeloCodigoNormalizado() {
        when(cupons.findByCodigo("NATAL")).thenReturn(Optional.of(cupom().build()));
        Pedido pedido = pedido(" natal ");

        service.aplicar(pedido);

        assertThat(pedido.getCupomId()).isEqualTo(7L);
        assertThat(pedido.getCodigoCupom()).isEqualTo("NATAL");
        assertThat(pedido.getDescontoItens()).isEqualByComparingTo("20.00");
        assertThat(pedido.getProdutosAdicionados()).extracting(ItemProdutoPedido::getValorDesconto)
                .usingElementComparator(BigDecimal::compareTo)
                .containsExactly(new BigDecimal("10.00"), new BigDecimal("10.00"));
        assertThat(pedido.calcularValorTotal()).isEqualByComparingTo("200.00");
    }

    @Test
    void cupomDeFreteDescontaOFrete() {
        when(cupons.findByCodigo("NATAL")).thenReturn(Optional.of(cupom().alvo(AlvoDescontoEnum.FRETE)
                .valor(new BigDecimal("100")).build()));
        Pedido pedido = pedido("NATAL");

        service.aplicar(pedido);

        assertThat(pedido.getDescontoFrete()).isEqualByComparingTo("20.00");
        assertThat(pedido.getDescontoItens()).isEqualByComparingTo("0");
    }

    @Test
    void cupomForaDaValidadeERecusadoPeloRelogio() {
        when(cupons.findByCodigo("NATAL")).thenReturn(Optional.of(cupom().validoAte(AGORA).build()));

        assertThatThrownBy(() -> service.aplicar(pedido("NATAL")))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage("O cupom expirou.");
    }

    @Test
    void primeiroPedidoUsaOsPedidosNaoCanceladosDoCliente() {
        when(cupons.findByCodigo("NATAL")).thenReturn(Optional.of(cupom()
                .grupos(List.of(grupo(CampoRegraCupom.CLIENTE_PEDIDOS_ANTERIORES, OperadorRegraCupom.IGUAL, "0"))).build()));
        when(pedidos.contarPedidosNaoCancelados(30L)).thenReturn(1L);

        assertThatThrownBy(() -> service.aplicar(pedido("NATAL")))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage(Cupom.NAO_SE_APLICA);

        when(pedidos.contarPedidosNaoCancelados(30L)).thenReturn(0L);
        Pedido pedido = pedido("NATAL");
        service.aplicar(pedido);
        assertThat(pedido.getCupomId()).isEqualTo(7L);
    }

    @Test
    void contextoLevaUfFormaDePagamentoServicoEDataDoPedidoEmSaoPaulo() {
        when(cupons.findByCodigo("NATAL")).thenReturn(Optional.of(cupom().grupos(List.of(new GrupoRegraCupom(null, 1, List.of(
                RegraCupom.comValor(CampoRegraCupom.PEDIDO_UF_ENTREGA, OperadorRegraCupom.IGUAL, "SP"),
                RegraCupom.comValor(CampoRegraCupom.PEDIDO_FORMA_PAGAMENTO, OperadorRegraCupom.IGUAL, "PIX"),
                RegraCupom.comValor(CampoRegraCupom.PEDIDO_SERVICO_ENTREGA, OperadorRegraCupom.IGUAL, "3"),
                RegraCupom.comValor(CampoRegraCupom.PEDIDO_DATA, OperadorRegraCupom.IGUAL, "2026-12-16"),
                RegraCupom.comValor(CampoRegraCupom.CLIENTE_ANIVERSARIANTE_DO_MES, OperadorRegraCupom.IGUAL, "true"),
                RegraCupom.comValor(CampoRegraCupom.CLIENTE_DATA_CADASTRO, OperadorRegraCupom.IGUAL, "2026-01-10"),
                RegraCupom.comValor(CampoRegraCupom.CLIENTE_EMAIL_CONFIRMADO, OperadorRegraCupom.IGUAL, "false")))))
                .build()));
        Pedido pedido = pedido("NATAL");

        service.aplicar(pedido);

        assertThat(pedido.getCupomId()).isEqualTo(7L);
    }

    @Test
    void dataDoPedidoEDoDiaEmSaoPauloMesmoDepoisDas21h() {
        CupomPedidoServiceImpl noite = new CupomPedidoServiceImpl(cupons, usos, pedidos,
                Clock.fixed(Instant.parse("2026-12-17T01:30:00Z"), ZoneOffset.UTC)); // 16/12 22h30 em Brasília
        when(cupons.findByCodigo("NATAL")).thenReturn(Optional.of(cupom().validoAte(AGORA.plus(Duration.ofDays(5)))
                .grupos(List.of(grupo(CampoRegraCupom.PEDIDO_DATA, OperadorRegraCupom.IGUAL, "2026-12-16"))).build()));
        Pedido pedido = pedido("NATAL");

        noite.aplicar(pedido);

        assertThat(pedido.getCupomId()).isEqualTo(7L);
    }

    @Test
    void clienteQueJaAtingiuOLimiteERecusadoAntesDeGravar() {
        when(cupons.findByCodigo("NATAL")).thenReturn(Optional.of(cupom().limiteUsosPorCliente(1).build()));
        when(usos.contarUsosAtivos(7L, 30L)).thenReturn(1L);

        assertThatThrownBy(() -> service.aplicar(pedido("NATAL")))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Você já usou este cupom o número máximo de vezes.");
    }

    // ---- registrarUso ----

    private static Pedido criadoComCupom() {
        Pedido pedido = pedido("NATAL");
        pedido.setId(55L);
        pedido.aplicarCupom(7L, "NATAL", new AplicacaoCupom(
                List.of(new BigDecimal("10.00"), new BigDecimal("10.00")), new BigDecimal("2.50")));
        return pedido;
    }

    @Test
    void pedidoSemCupomNaoReservaNada() {
        Pedido pedido = pedido(null);
        pedido.setId(55L);

        service.registrarUso(pedido);

        verifyNoInteractions(cupons, usos);
    }

    @Test
    void reservaEGravaOUsoComODescontoTotal() {
        when(cupons.findById(7L)).thenReturn(cupom().build());

        service.registrarUso(criadoComCupom());

        verify(cupons).reservarUso(7L);
        ArgumentCaptor<UsoCupom> uso = ArgumentCaptor.forClass(UsoCupom.class);
        verify(usos).salvar(uso.capture());
        assertThat(uso.getValue().getCupomId()).isEqualTo(7L);
        assertThat(uso.getValue().getPedidoId()).isEqualTo(55L);
        assertThat(uso.getValue().getClienteId()).isEqualTo(30L);
        assertThat(uso.getValue().getValorDesconto()).isEqualByComparingTo("22.50");
        assertThat(uso.getValue().ativo()).isTrue();
    }

    @Test
    void cupomEsgotadoNaReservaERecusado() {
        when(cupons.reservarUso(7L)).thenReturn(false);

        assertThatThrownBy(() -> service.registrarUso(criadoComCupom()))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage("O cupom esgotou.");
        verify(usos, never()).salvar(any());
    }

    @Test
    void limitePorClienteConferidoDepoisDaReserva() {
        when(cupons.findById(7L)).thenReturn(cupom().limiteUsosPorCliente(2).build());
        when(usos.contarUsosAtivos(7L, 30L)).thenReturn(2L);

        assertThatThrownBy(() -> service.registrarUso(criadoComCupom()))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Você já usou este cupom o número máximo de vezes.");
        verify(usos, never()).salvar(any());
    }

    // ---- liberarUso ----

    @Test
    void cancelamentoLiberaOUsoAtivo() {
        UsoCupom uso = UsoCupom.registrar(7L, 55L, 30L, BigDecimal.TEN, AGORA.minus(Duration.ofDays(1)));
        when(usos.findByPedidoId(55L)).thenReturn(Optional.of(uso));

        service.liberarUso(55L);

        verify(cupons).liberarUso(7L);
        verify(usos).salvar(uso);
        assertThat(uso.ativo()).isFalse();
        assertThat(uso.getLiberadoEm()).isEqualTo(AGORA);
    }

    @Test
    void usoJaLiberadoNaoLiberaDeNovo() {
        UsoCupom uso = UsoCupom.registrar(7L, 55L, 30L, BigDecimal.TEN, AGORA.minus(Duration.ofDays(1)));
        uso.liberar(AGORA.minus(Duration.ofHours(1)));
        when(usos.findByPedidoId(55L)).thenReturn(Optional.of(uso));

        service.liberarUso(55L);

        verify(cupons, never()).liberarUso(anyLong());
        verify(usos, never()).salvar(any());
    }

    @Test
    void pedidoSemUsoNaoFazNada() {
        when(usos.findByPedidoId(55L)).thenReturn(Optional.empty());

        service.liberarUso(55L);

        verifyNoInteractions(cupons);
    }
}
