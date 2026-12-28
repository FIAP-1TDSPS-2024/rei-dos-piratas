package br.com.fiap.rei_dos_piratas.domain.entity;

import br.com.fiap.rei_dos_piratas.domain.Enum.CategoriaEnum;
import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Gêneros do produto (N:N): o principal ({@code categoria}) sempre faz parte da lista. */
class ProdutoGenerosTest {

    private static final Genero ACAO = new Genero(1L, "ACAO", "Ação");
    private static final Genero AVENTURA = new Genero(2L, "AVENTURA", "Aventura");
    private static final Genero DRAMA = new Genero(4L, "DRAMA", "Drama");
    private static final List<Genero> CADASTRADOS = List.of(ACAO, AVENTURA, DRAMA);

    private static Produto produto(CategoriaEnum principal, List<Genero> generos) {
        Produto produto = new Produto(1L);
        produto.setCategoria(principal);
        produto.setGeneros(generos);
        return produto;
    }

    @Test
    void trocaOsCodigosPelosGenerosCadastradosEIncluiOPrincipal() {
        Produto produto = produto(CategoriaEnum.ACAO, List.of(Genero.valueOf("DRAMA"), Genero.valueOf("DRAMA")));

        produto.definirGeneros(CADASTRADOS, null);

        assertThat(produto.getGeneros()).containsExactly(ACAO, DRAMA);
    }

    @Test
    void produtoNovoSemGenerosFicaSoComOPrincipal() {
        Produto produto = produto(CategoriaEnum.AVENTURA, null);

        produto.definirGeneros(CADASTRADOS, null);

        assertThat(produto.getGeneros()).containsExactly(AVENTURA);
    }

    @Test
    void edicaoSemInformarGenerosMantemOsAtuais() {
        Produto produto = produto(CategoriaEnum.ACAO, null);

        produto.definirGeneros(CADASTRADOS, produto(CategoriaEnum.ACAO, List.of(ACAO, DRAMA)));

        assertThat(produto.getGeneros()).containsExactly(ACAO, DRAMA);
    }

    @Test
    void edicaoQueSoTrocaOPrincipalTiraOPrincipalAntigo() {
        Produto produto = produto(CategoriaEnum.AVENTURA, null);

        produto.definirGeneros(CADASTRADOS, produto(CategoriaEnum.ACAO, List.of(ACAO, DRAMA)));

        assertThat(produto.getGeneros()).containsExactly(AVENTURA, DRAMA);
    }

    @Test
    void listaVaziaDeixaSoOPrincipal() {
        Produto produto = produto(CategoriaEnum.ACAO, List.of());

        produto.definirGeneros(CADASTRADOS, produto(CategoriaEnum.ACAO, List.of(ACAO, DRAMA)));

        assertThat(produto.getGeneros()).containsExactly(ACAO);
    }

    @Test
    void generoNaoCadastradoERecusado() {
        Produto produto = produto(CategoriaEnum.ACAO, List.of(Genero.valueOf("INEXISTENTE")));

        assertThatThrownBy(() -> produto.definirGeneros(CADASTRADOS, null)).isInstanceOf(RegraDeNegocioException.class);
    }

    @Test
    void textosDePesquisaVemDoNomeDaDescricaoEDoAutor() {
        Produto produto = produto(CategoriaEnum.ACAO, null);
        produto.setNome("Edição Única");
        produto.setDescricao("Coleção completa");
        produto.setAutor("José Ávila");

        assertThat(produto.textoBusca()).isEqualTo("edicao unica colecao completa");
        assertThat(produto.autorBusca()).isEqualTo("jose avila");
    }
}
