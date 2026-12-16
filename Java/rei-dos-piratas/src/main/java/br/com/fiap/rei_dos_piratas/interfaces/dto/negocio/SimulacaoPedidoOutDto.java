package br.com.fiap.rei_dos_piratas.interfaces.dto.negocio;

import java.math.BigDecimal;

/**
 * Prévia dos valores do checkout, calculada como na criação do pedido (nada é gravado nem reservado).
 * {@code subtotal} e {@code valorFrete} são cheios; {@code valorTotal} já tem o desconto.
 * {@code codigoCupom} é nulo quando não foi informado cupom.
 */
public record SimulacaoPedidoOutDto(
        BigDecimal subtotal,
        BigDecimal valorFrete,
        BigDecimal descontoItens,
        BigDecimal descontoFrete,
        BigDecimal valorTotal,
        String codigoCupom
) {}
