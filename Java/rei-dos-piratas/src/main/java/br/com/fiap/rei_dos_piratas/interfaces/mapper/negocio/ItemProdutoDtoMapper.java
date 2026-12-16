package br.com.fiap.rei_dos_piratas.interfaces.mapper.negocio;

import br.com.fiap.rei_dos_piratas.domain.entity.ItemProdutoCarrinho;
import br.com.fiap.rei_dos_piratas.domain.entity.ItemProdutoPedido;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.ItemProdutoOutDto;

public class ItemProdutoDtoMapper {

    public static ItemProdutoOutDto toDto(ItemProdutoPedido itemProdutoPedido) {
        return new ItemProdutoOutDto(
                ProdutoDtoMapper.toDto(itemProdutoPedido.getProduto()),
                itemProdutoPedido.getQuantidade(), itemProdutoPedido.getPrecoUnitario(),
                itemProdutoPedido.getId(),
                itemProdutoPedido.getValorDesconto() == null ? java.math.BigDecimal.ZERO : itemProdutoPedido.getValorDesconto()
        );
    }

    public static ItemProdutoOutDto toDto(ItemProdutoCarrinho itemProdutoCarrinho) {
        return new ItemProdutoOutDto(
                ProdutoDtoMapper.toDto(itemProdutoCarrinho.getProduto()),
                itemProdutoCarrinho.getQuantidade(), itemProdutoCarrinho.getPrecoUnitario()
        );
    }

    private ItemProdutoDtoMapper() {}
}
