package br.com.fiap.rei_dos_piratas.domain.entity;

import br.com.fiap.rei_dos_piratas.domain.entity.cupom.AplicacaoCupom;
import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Descontos de cupom no pedido: total, frete cobrado e valor pago por item. */
class PedidoCupomTest {

    private static ItemProdutoPedido item(String preco, int quantidade) {
        return new ItemProdutoPedido(null, new Produto(), quantidade, new BigDecimal(preco));
    }

    private static Pedido pedido(String frete, ItemProdutoPedido... itens) {
        Pedido pedido = new Pedido();
        pedido.setProdutosAdicionados(new ArrayList<>(List.of(itens)));
        pedido.setValorFrete(new BigDecimal(frete));
        return pedido;
    }

    private static List<BigDecimal> valores(String... valores) {
        return java.util.Arrays.stream(valores).map(BigDecimal::new).toList();
    }

    @Test
    void semCupomOsDescontosSaoZeroEOTotalEItensMaisFrete() {
        Pedido pedido = pedido("20.00", item("45.90", 2), item("120.00", 1));

        assertThat(pedido.getDescontoItens()).isEqualByComparingTo("0");
        assertThat(pedido.getDescontoFrete()).isEqualByComparingTo("0");
        assertThat(pedido.getProdutosAdicionados().get(0).getValorDesconto()).isEqualByComparingTo("0");
        assertThat(pedido.calcularValorTotal()).isEqualByComparingTo("231.80");
        assertThat(pedido.freteCobrado()).isEqualByComparingTo("20.00");
    }

    @Test
    void cupomNosItensGuardaODescontoDeCadaItemEReduzOTotal() {
        Pedido pedido = pedido("20.00", item("45.90", 2), item("120.00", 1));

        pedido.aplicarCupom(5L, "NATAL", new AplicacaoCupom(valores("9.18", "12.00"), BigDecimal.ZERO));

        assertThat(pedido.getCupomId()).isEqualTo(5L);
        assertThat(pedido.getCodigoCupom()).isEqualTo("NATAL");
        assertThat(pedido.getProdutosAdicionados()).extracting(ItemProdutoPedido::getValorDesconto)
                .usingElementComparator(BigDecimal::compareTo).containsExactly(new BigDecimal("9.18"), new BigDecimal("12.00"));
        assertThat(pedido.getDescontoItens()).isEqualByComparingTo("21.18");
        assertThat(pedido.getDescontoFrete()).isEqualByComparingTo("0");
        assertThat(pedido.calcularValorTotal()).isEqualByComparingTo("210.62");
    }

    @Test
    void cupomNoFreteReduzOFreteCobradoEOTotal() {
        Pedido pedido = pedido("20.00", item("45.90", 1));

        pedido.aplicarCupom(5L, "FRETEGRATIS", new AplicacaoCupom(valores("0"), new BigDecimal("20.00")));

        assertThat(pedido.getValorFrete()).isEqualByComparingTo("20.00");
        assertThat(pedido.getDescontoFrete()).isEqualByComparingTo("20.00");
        assertThat(pedido.freteCobrado()).isEqualByComparingTo("0");
        assertThat(pedido.calcularValorTotal()).isEqualByComparingTo("45.90");
    }

    @Test
    void aplicacaoComOutroNumeroDeItensERecusada() {
        Pedido pedido = pedido("20.00", item("45.90", 1), item("10.00", 1));

        assertThatThrownBy(() -> pedido.aplicarCupom(5L, "X", new AplicacaoCupom(valores("1.00"), BigDecimal.ZERO)))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("O desconto do cupom não corresponde aos itens do pedido.");
    }

    @Test
    void calcularTotalSemFreteERecusado() {
        Pedido pedido = pedido("20.00", item("45.90", 1));
        pedido.setValorFrete(null);

        assertThatThrownBy(pedido::calcularValorTotal)
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Consulte o valor do frete do pedido antes do cálculo de valor total");
    }

    @Test
    void itemSemDescontoTemValorPagoIgualAoBruto() {
        ItemProdutoPedido item = item("45.90", 2);

        assertThat(item.subtotal()).isEqualByComparingTo("91.80");
        assertThat(item.valorPago()).isEqualByComparingTo("91.80");
        assertThat(item.valorPagoPor(1)).isEqualByComparingTo("45.90");
    }

    @Test
    void valorPagoPorParteDaQuantidadeEProporcionalEArredondadoParaBaixo() {
        ItemProdutoPedido item = item("10.00", 3);
        item.setValorDesconto(new BigDecimal("1.00")); // pago 29,00 por 3 unidades

        assertThat(item.valorPago()).isEqualByComparingTo("29.00");
        assertThat(item.valorPagoPor(1)).isEqualByComparingTo("9.66");
        assertThat(item.valorPagoPor(2)).isEqualByComparingTo("19.33");
        assertThat(item.valorPagoPor(3)).isEqualByComparingTo("29.00");
    }

    @Test
    void descontoNuloNoItemContaComoZero() {
        ItemProdutoPedido item = item("10.00", 1);
        item.setValorDesconto(null);

        assertThat(item.valorPago()).isEqualByComparingTo("10.00");
    }
}
