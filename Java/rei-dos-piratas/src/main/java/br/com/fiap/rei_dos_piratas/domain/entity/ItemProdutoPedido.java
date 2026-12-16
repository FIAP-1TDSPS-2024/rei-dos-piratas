package br.com.fiap.rei_dos_piratas.domain.entity;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import java.math.BigDecimal;
import java.math.RoundingMode;

@Data
public class ItemProdutoPedido {
    private Long id;

    @NotNull(message = "O produto não pode ser nulo")
    private Produto produto;

    @Min(value = 1, message = "A quantidade deve ser pelo menos 1")
    private int quantidade;

    @NotNull(message = "O preco unitario e obrigatorio")
    @jakarta.validation.constraints.DecimalMin(value = "0.0", message = "O preco unitario nao pode ser negativo")
    @jakarta.validation.constraints.Digits(integer = 10, fraction = 2)
    private BigDecimal precoUnitario;

    /** Desconto de cupom sobre o item inteiro (todas as unidades); zero sem cupom. */
    @jakarta.validation.constraints.DecimalMin(value = "0.0", message = "O desconto do item não pode ser negativo")
    private BigDecimal valorDesconto = BigDecimal.ZERO;

    public ItemProdutoPedido(Long id, Produto produto, int quantidade, BigDecimal precoUnitario) {
        this.id = id;
        this.produto = produto;
        this.quantidade = quantidade;
        this.precoUnitario = precoUnitario;
    }

    public ItemProdutoPedido(Long id, Produto produto, int quantidade) {
        this(id, produto, quantidade, produto.getPreco());
    }

    public ItemProdutoPedido(Produto produto, int quantidade) {
        this.produto = produto;
        this.quantidade = quantidade;
        this.precoUnitario = produto.getPreco();
    }

    /** Preço unitário vezes a quantidade, sem desconto. */
    public BigDecimal subtotal() {
        return precoUnitario.multiply(BigDecimal.valueOf(quantidade));
    }

    /** O que o cliente pagou pelo item: subtotal menos o desconto. */
    public BigDecimal valorPago() {
        return subtotal().subtract(valorDesconto == null ? BigDecimal.ZERO : valorDesconto);
    }

    /** Parte do valor pago correspondente a {@code unidades}, arredondada para baixo (nunca passa do pago). */
    public BigDecimal valorPagoPor(int unidades) {
        if (unidades >= quantidade) {
            return valorPago();
        }
        return valorPago().multiply(BigDecimal.valueOf(unidades))
                .divide(BigDecimal.valueOf(quantidade), 2, RoundingMode.DOWN);
    }
}
