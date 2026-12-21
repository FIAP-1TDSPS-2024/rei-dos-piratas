package br.com.fiap.rei_dos_piratas.domain.entity;

import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import br.com.fiap.rei_dos_piratas.domain.exceptions.EstoqueInsuficienteException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;

import java.util.List;
import java.util.Optional;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class Carrinho {
    private Long id;

    @Size(min = 1, message = "O pedido deve ter pelo menos um produto")
    @jakarta.validation.Valid
    private List<ItemProdutoCarrinho> produtosAdicionados;

    /**
     * Soma a quantidade na linha do produto (ou cria a linha). A quantidade final não passa do estoque.
     */
    public void adicionar(Produto produto, int quantidade) {
        if (quantidade < 1) {
            throw new RegraDeNegocioException("A quantidade deve ser pelo menos 1.");
        }
        produto.exigirDisponivel();
        Optional<ItemProdutoCarrinho> existente = itemDo(produto);
        int novaQuantidade = existente.map(ItemProdutoCarrinho::getQuantidade).orElse(0) + quantidade;
        exigirEstoque(produto, novaQuantidade);

        if (existente.isPresent()) {
            existente.get().setQuantidade(novaQuantidade);
            existente.get().setPrecoUnitario(produto.getPreco());
        } else {
            this.produtosAdicionados.add(new ItemProdutoCarrinho(produto, quantidade));
        }
    }

    /**
     * Troca a quantidade do produto que já está no carrinho; zero tira o item. Só o aumento exige produto
     * disponível e estoque: diminuir ou tirar vale mesmo para produto desativado ou com estoque menor.
     */
    public void definirQuantidade(Produto produto, int quantidade) {
        if (quantidade < 0) {
            throw new RegraDeNegocioException("A quantidade não pode ser negativa.");
        }
        ItemProdutoCarrinho item = itemDo(produto)
                .orElseThrow(() -> new RegraDeNegocioException("Esse produto não foi incluído no carrinho."));

        if (quantidade == 0) {
            this.produtosAdicionados.remove(item);
            return;
        }
        if (quantidade > item.getQuantidade()) {
            produto.exigirDisponivel();
            exigirEstoque(produto, quantidade);
        }
        item.setQuantidade(quantidade);
        item.setPrecoUnitario(produto.getPreco());
    }

    private Optional<ItemProdutoCarrinho> itemDo(Produto produto) {
        return this.produtosAdicionados.stream()
                .filter(item -> item.getProduto().getId().equals(produto.getId()))
                .findFirst();
    }

    private static void exigirEstoque(Produto produto, int quantidade) {
        if (quantidade > produto.getEstoque()) {
            throw new EstoqueInsuficienteException("Estoque insuficiente! O produto " + produto.getNome()
                    + " tem apenas " + produto.getEstoque() + " unidade(s) em estoque.");
        }
    }
}
