package br.com.fiap.rei_dos_piratas.interfaces.dto.negocio;

import br.com.fiap.rei_dos_piratas.domain.Enum.TipoPagamentoEnum;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record PedidoInDto(
        @NotNull
        Long freteServiceId,
        @NotNull
        Long EnderecoEntregaId,
        @NotNull
        List<ItemProdutoInDto> produtosAdicionados,
        @NotNull
        TipoPagamentoEnum tipoPagamento,
        @Valid
        CartaoPedidoInDto cartao,
        // Código do cupom de desconto (opcional; maiúsculas e espaços não importam)
        @Size(max = 40, message = "O código do cupom deve ter até 40 caracteres")
        String codigoCupom
) {
    public PedidoInDto(Long freteServiceId, Long EnderecoEntregaId, List<ItemProdutoInDto> produtosAdicionados, TipoPagamentoEnum tipoPagamento) {
        this(freteServiceId, EnderecoEntregaId, produtosAdicionados, tipoPagamento, null, null);
    }

    public PedidoInDto(Long freteServiceId, Long EnderecoEntregaId, List<ItemProdutoInDto> produtosAdicionados,
                       TipoPagamentoEnum tipoPagamento, CartaoPedidoInDto cartao) {
        this(freteServiceId, EnderecoEntregaId, produtosAdicionados, tipoPagamento, cartao, null);
    }
}
