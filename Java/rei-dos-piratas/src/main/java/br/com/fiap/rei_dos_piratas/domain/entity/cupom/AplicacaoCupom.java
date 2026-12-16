package br.com.fiap.rei_dos_piratas.domain.entity.cupom;

import java.math.BigDecimal;
import java.util.List;

/**
 * Resultado de aplicar um cupom: o desconto de cada item (na ordem dos itens do contexto; zero nos não elegíveis)
 * e o desconto do frete.
 */
public record AplicacaoCupom(List<BigDecimal> descontoPorItem, BigDecimal descontoFrete) {

    public AplicacaoCupom {
        descontoPorItem = List.copyOf(descontoPorItem);
    }

    public BigDecimal descontoItens() {
        return descontoPorItem.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public BigDecimal descontoTotal() {
        return descontoItens().add(descontoFrete);
    }
}
