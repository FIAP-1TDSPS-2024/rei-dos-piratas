package br.com.fiap.rei_dos_piratas.domain.entity;

import br.com.fiap.rei_dos_piratas.domain.exceptions.EstoqueInsuficienteException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CarrinhoTest {

    private Produto produto(long id, int estoque, String preco) {
        Produto produto = new Produto(id);
        produto.setNome("Mangá " + id);
        produto.setEstoque(estoque);
        produto.setPreco(new BigDecimal(preco));
        return produto;
    }

    private Carrinho carrinhoCom(Produto produto, int quantidade) {
        Carrinho carrinho = new Carrinho(1L, new ArrayList<>());
        carrinho.getProdutosAdicionados().add(new ItemProdutoCarrinho(10L, produto, quantidade, new BigDecimal("1.00")));
        return carrinho;
    }

    // ---- adicionar ----

    @Test
    @DisplayName("Adicionar produto novo cria uma linha com a quantidade e o preço atual")
    void adicionarProdutoNovoCriaLinha() {
        Carrinho carrinho = new Carrinho(1L, new ArrayList<>());

        carrinho.adicionar(produto(7L, 10, "80.00"), 2);

        assertThat(carrinho.getProdutosAdicionados()).singleElement().satisfies(item -> {
            assertThat(item.getQuantidade()).isEqualTo(2);
            assertThat(item.getPrecoUnitario()).isEqualByComparingTo("80.00");
        });
    }

    @Test
    @DisplayName("Adicionar produto que já está no carrinho soma na mesma linha e atualiza o preço")
    void adicionarProdutoExistenteSomaNaMesmaLinha() {
        Produto produto = produto(7L, 10, "80.00");
        Carrinho carrinho = carrinhoCom(produto, 2);

        carrinho.adicionar(produto, 3);

        assertThat(carrinho.getProdutosAdicionados()).singleElement().satisfies(item -> {
            assertThat(item.getQuantidade()).isEqualTo(5);
            assertThat(item.getId()).isEqualTo(10L);
            assertThat(item.getPrecoUnitario()).isEqualByComparingTo("80.00");
        });
    }

    @Test
    @DisplayName("Adicionar recusa quando a soma com o que já está no carrinho passa do estoque")
    void adicionarRecusaQuandoSomaPassaDoEstoque() {
        Produto produto = produto(7L, 3, "80.00");
        Carrinho carrinho = carrinhoCom(produto, 2);

        assertThatThrownBy(() -> carrinho.adicionar(produto, 2))
                .isInstanceOf(EstoqueInsuficienteException.class)
                .hasMessageContaining("3");
        assertThat(carrinho.getProdutosAdicionados().get(0).getQuantidade()).isEqualTo(2);
    }

    @Test
    @DisplayName("Adicionar recusa quantidade menor que 1")
    void adicionarRecusaQuantidadeMenorQueUm() {
        Carrinho carrinho = new Carrinho(1L, new ArrayList<>());

        assertThatThrownBy(() -> carrinho.adicionar(produto(7L, 10, "80.00"), 0))
                .isInstanceOf(RegraDeNegocioException.class);
        assertThat(carrinho.getProdutosAdicionados()).isEmpty();
    }

    @Test
    @DisplayName("Adicionar recusa produto desativado")
    void adicionarRecusaProdutoDesativado() {
        Produto produto = produto(7L, 10, "80.00");
        produto.desativar();
        Carrinho carrinho = new Carrinho(1L, new ArrayList<>());

        assertThatThrownBy(() -> carrinho.adicionar(produto, 1))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("não está mais disponível");
    }

    // ---- definirQuantidade ----

    @Test
    @DisplayName("Definir quantidade troca a quantidade do item (não soma)")
    void definirQuantidadeTrocaAQuantidade() {
        Produto produto = produto(7L, 10, "80.00");
        Carrinho carrinho = carrinhoCom(produto, 1);

        carrinho.definirQuantidade(produto, 4);

        assertThat(carrinho.getProdutosAdicionados()).singleElement().satisfies(item -> {
            assertThat(item.getQuantidade()).isEqualTo(4);
            assertThat(item.getPrecoUnitario()).isEqualByComparingTo("80.00");
        });
    }

    @Test
    @DisplayName("Definir quantidade zero tira o item do carrinho")
    void definirQuantidadeZeroRemoveOItem() {
        Produto produto = produto(7L, 10, "80.00");
        Carrinho carrinho = carrinhoCom(produto, 3);

        carrinho.definirQuantidade(produto, 0);

        assertThat(carrinho.getProdutosAdicionados()).isEmpty();
    }

    @Test
    @DisplayName("Definir quantidade acima do estoque é recusado")
    void definirQuantidadeAcimaDoEstoqueRecusa() {
        Produto produto = produto(7L, 3, "80.00");
        Carrinho carrinho = carrinhoCom(produto, 1);

        assertThatThrownBy(() -> carrinho.definirQuantidade(produto, 4))
                .isInstanceOf(EstoqueInsuficienteException.class);
        assertThat(carrinho.getProdutosAdicionados().get(0).getQuantidade()).isEqualTo(1);
    }

    @Test
    @DisplayName("Diminuir continua permitido quando o estoque caiu abaixo do que está no carrinho")
    void diminuirPermitidoMesmoComEstoqueMenor() {
        Produto produto = produto(7L, 2, "80.00");
        Carrinho carrinho = carrinhoCom(produto, 5);

        carrinho.definirQuantidade(produto, 4);

        assertThat(carrinho.getProdutosAdicionados().get(0).getQuantidade()).isEqualTo(4);
    }

    @Test
    @DisplayName("Diminuir ou tirar produto desativado continua permitido")
    void diminuirProdutoDesativadoPermitido() {
        Produto produto = produto(7L, 10, "80.00");
        produto.desativar();
        Carrinho carrinho = carrinhoCom(produto, 3);

        carrinho.definirQuantidade(produto, 1);
        assertThat(carrinho.getProdutosAdicionados().get(0).getQuantidade()).isEqualTo(1);

        carrinho.definirQuantidade(produto, 0);
        assertThat(carrinho.getProdutosAdicionados()).isEmpty();
    }

    @Test
    @DisplayName("Aumentar produto desativado é recusado")
    void aumentarProdutoDesativadoRecusa() {
        Produto produto = produto(7L, 10, "80.00");
        produto.desativar();
        Carrinho carrinho = carrinhoCom(produto, 1);

        assertThatThrownBy(() -> carrinho.definirQuantidade(produto, 2))
                .isInstanceOf(RegraDeNegocioException.class);
    }

    @Test
    @DisplayName("Definir quantidade negativa é recusado")
    void definirQuantidadeNegativaRecusa() {
        Produto produto = produto(7L, 10, "80.00");
        Carrinho carrinho = carrinhoCom(produto, 1);

        assertThatThrownBy(() -> carrinho.definirQuantidade(produto, -1))
                .isInstanceOf(RegraDeNegocioException.class);
        assertThat(carrinho.getProdutosAdicionados().get(0).getQuantidade()).isEqualTo(1);
    }

    @Test
    @DisplayName("Definir quantidade de produto que não está no carrinho é recusado")
    void definirQuantidadeDeProdutoForaDoCarrinhoRecusa() {
        Carrinho carrinho = new Carrinho(1L, new ArrayList<>());

        assertThatThrownBy(() -> carrinho.definirQuantidade(produto(7L, 10, "80.00"), 2))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("não foi incluído");
    }
}
