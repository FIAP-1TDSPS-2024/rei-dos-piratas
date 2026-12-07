package br.com.fiap.rei_dos_piratas.domain.gateway;

import java.math.BigDecimal;

/** Linha de produto nos modelos de e-mail de pedido e de devolucao. */
public record ItemEmail(String nome, int quantidade, BigDecimal valorUnitario) {

    public BigDecimal subtotal() {
        return valorUnitario.multiply(BigDecimal.valueOf(quantidade));
    }
}
