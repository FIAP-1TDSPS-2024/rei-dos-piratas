package br.com.fiap.rei_dos_piratas.infrastructure.mapper.jpa.negocio;

import br.com.fiap.rei_dos_piratas.domain.entity.ItemProdutoCarrinho;
import br.com.fiap.rei_dos_piratas.domain.entity.ItemProdutoPedido;
import br.com.fiap.rei_dos_piratas.infrastructure.entity.negocio.JpaProdutosCarrinhoEntity;
import br.com.fiap.rei_dos_piratas.infrastructure.entity.negocio.JpaProdutosPedidoEntity;

public class JpaItemProdutoMapper {


    public static ItemProdutoCarrinho toEntity(JpaProdutosCarrinhoEntity jpaProdutosCarrinhoEntity) {
        return new ItemProdutoCarrinho(
                jpaProdutosCarrinhoEntity.getId(),
                JpaProdutoMapper.toEntity(jpaProdutosCarrinhoEntity.getProduto()),
                jpaProdutosCarrinhoEntity.getQuantidade(), jpaProdutosCarrinhoEntity.getPrecoUnitario());
    }

    public static ItemProdutoPedido toEntity(JpaProdutosPedidoEntity jpaProdutosPedidoEntity) {
        ItemProdutoPedido item = new ItemProdutoPedido(
                jpaProdutosPedidoEntity.getId(),
                JpaProdutoMapper.toEntity(jpaProdutosPedidoEntity.getProduto()),
                jpaProdutosPedidoEntity.getQuantidade(), jpaProdutosPedidoEntity.getPrecoUnitario());
        item.setValorDesconto(jpaProdutosPedidoEntity.getValorDesconto());
        return item;
    }

    public static JpaProdutosPedidoEntity toJpaProdutosPedidosEntity(ItemProdutoPedido itemProdutoPedido){
        return new JpaProdutosPedidoEntity(
                itemProdutoPedido.getId(),
                JpaProdutoMapper.toJpaEntity(itemProdutoPedido.getProduto()),
                null,
                itemProdutoPedido.getQuantidade(), itemProdutoPedido.getPrecoUnitario(),
                itemProdutoPedido.getValorDesconto() == null ? java.math.BigDecimal.ZERO : itemProdutoPedido.getValorDesconto()
        );
    }

    public static JpaProdutosCarrinhoEntity toJpaProdutosCarrinhoEntity(ItemProdutoCarrinho itemProdutoPedido){
        return new JpaProdutosCarrinhoEntity(
                itemProdutoPedido.getId(),
                JpaProdutoMapper.toJpaEntity(itemProdutoPedido.getProduto()),
                null,
                itemProdutoPedido.getQuantidade(), itemProdutoPedido.getPrecoUnitario()
        );
    }

    public static JpaProdutosPedidoEntity toJpaPedidoProdutoReference(Long itemPedidoId) {
        JpaProdutosPedidoEntity entity = new JpaProdutosPedidoEntity();
        entity.setId(itemPedidoId);
        return entity;
    }

    private JpaItemProdutoMapper() {}
}
