package br.com.fiap.rei_dos_piratas.domain.entity.cupom;

import br.com.fiap.rei_dos_piratas.domain.Enum.TipoPagamentoEnum;
import br.com.fiap.rei_dos_piratas.domain.entity.ItemProdutoPedido;
import lombok.Builder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Dados do pedido e do cliente sobre os quais as regras do cupom são avaliadas. Montado pelo serviço; o domínio
 * não consulta o banco. {@code pedidosAnterioresCliente} não conta pedidos cancelados.
 */
@Builder(toBuilder = true)
public record ContextoCupom(
        List<ItemProdutoPedido> itens,
        BigDecimal valorFrete,
        TipoPagamentoEnum formaPagamento,
        String ufEntrega,
        Long servicoEntrega,
        LocalDate dataPedido,
        LocalDate dataCadastroCliente,
        LocalDate dataNascimentoCliente,
        long pedidosAnterioresCliente,
        boolean emailConfirmadoCliente) {

    public ContextoCupom {
        itens = itens == null ? List.of() : List.copyOf(itens);
        valorFrete = valorFrete == null ? BigDecimal.ZERO : valorFrete;
    }

    /** Soma de preço unitário x quantidade de todos os itens, sem frete. */
    public BigDecimal subtotal() {
        return itens.stream().map(ContextoCupom::totalDoItem).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Unidades no pedido (soma das quantidades). */
    public long quantidadeItens() {
        return itens.stream().mapToLong(ItemProdutoPedido::getQuantidade).sum();
    }

    public static BigDecimal totalDoItem(ItemProdutoPedido item) {
        return item.getPrecoUnitario().multiply(BigDecimal.valueOf(item.getQuantidade()));
    }
}
