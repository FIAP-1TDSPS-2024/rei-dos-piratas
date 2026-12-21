package br.com.fiap.rei_dos_piratas.application.service;

import br.com.fiap.rei_dos_piratas.domain.Enum.TipoPagamentoEnum;
import br.com.fiap.rei_dos_piratas.domain.entity.Carrinho;
import br.com.fiap.rei_dos_piratas.domain.entity.Endereco;
import br.com.fiap.rei_dos_piratas.domain.entity.ItemProdutoPedido;
import br.com.fiap.rei_dos_piratas.domain.entity.Pedido;

public interface CarrinhoService {
    Carrinho adicionarProduto(ItemProdutoPedido itemProdutoPedido);
    Carrinho removerProduto(ItemProdutoPedido itemProdutoPedido);
    Carrinho limparCarrinho();
    Carrinho visualizarCarrinho();
    /** Troca a quantidade de um produto que já está no carrinho do cliente logado; zero tira o item. */
    Carrinho alterarQuantidade(Long produtoId, int quantidade);
    Pedido finalizarCompra(Endereco enderecoEntrega, Long freteServiceId, TipoPagamentoEnum tipoPagamento,
                           String codigoCupom);

    /** Sem cupom. */
    Pedido finalizarCompra(Endereco enderecoEntrega, Long freteServiceId, TipoPagamentoEnum tipoPagamento);
}
