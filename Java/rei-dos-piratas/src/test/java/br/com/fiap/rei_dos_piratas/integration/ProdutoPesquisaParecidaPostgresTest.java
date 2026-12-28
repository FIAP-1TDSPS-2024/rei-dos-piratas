package br.com.fiap.rei_dos_piratas.integration;

import br.com.fiap.rei_dos_piratas.application.service.ProdutoService;
import br.com.fiap.rei_dos_piratas.domain.Enum.CategoriaEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.CondicaoEnum;
import br.com.fiap.rei_dos_piratas.domain.entity.FiltroProduto;
import br.com.fiap.rei_dos_piratas.domain.entity.Produto;
import br.com.fiap.rei_dos_piratas.domain.entity.ResultadoPesquisa;
import br.com.fiap.rei_dos_piratas.domain.repository.FuncionarioRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.GeneroRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.InformacaoFiscalRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.ProdutoRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Tolerância a erro de digitação (pg_trgm): só roda contra o PostgreSQL, com o perfil postgresql-test. */
@SpringBootTest
@Transactional
@EnabledIfSystemProperty(named = "spring.profiles.active", matches = ".*postgresql-test.*")
class ProdutoPesquisaParecidaPostgresTest {

    @Autowired ProdutoService service;
    @Autowired ProdutoRepository produtos;
    @Autowired GeneroRepository generos;
    @Autowired InformacaoFiscalRepository perfis;
    @Autowired FuncionarioRepository funcionarios;
    @Autowired EntityManager em;

    private Long naruto;
    private Long nana;

    @BeforeEach
    void catalogo() {
        naruto = criar("Naruto Shippuden Volume 1", "A história do ninja da folha", "Masashi Kishimoto");
        nana = criar("Nana Volume 4 Especial", "Romance e drama em Tóquio", "Ai Yazawa");
        em.flush();
        em.clear();
    }

    private Long criar(String nome, String descricao, String autor) {
        Produto produto = new Produto(nome, descricao, autor, CategoriaEnum.ACAO, "https://example.com/manga.jpg",
                BigDecimal.TEN, BigDecimal.TEN, 5, null, null, null, new BigDecimal("0.30"), CondicaoEnum.NOVO, funcionarios.findById(1L));
        produto.setInformacaoFiscal(perfis.listarTodos().getFirst());
        produto.definirGeneros(generos.listAll(), null);
        return produtos.create(produto).getId();
    }

    private ResultadoPesquisa<Produto> pesquisar(String busca, String autor) {
        return service.pesquisar(new FiltroProduto(busca, autor, null, null, null, null, null), 0, 100);
    }

    private static List<Long> ids(ResultadoPesquisa<Produto> resultado) {
        return resultado.pagina().pageItems().stream().map(Produto::getId).toList();
    }

    @Test
    void achaComErroDeDigitacaoNaBuscaENoAutor() {
        for (String errada : List.of("narto", "naruot", "narto shipuden")) {
            ResultadoPesquisa<Produto> resultado = pesquisar(errada, null);
            assertThat(resultado.aproximada()).as(errada).isTrue();
            assertThat(ids(resultado)).as(errada).contains(naruto).doesNotContain(nana);
        }
        assertThat(ids(pesquisar(null, "kishimotu"))).containsExactly(naruto);
    }

    @Test
    void grafiaCertaContinuaExata() {
        ResultadoPesquisa<Produto> resultado = pesquisar("naruto", null);

        assertThat(resultado.aproximada()).isFalse();
        assertThat(ids(resultado)).contains(naruto);
    }

    @Test
    void textoSemNadaParecidoFicaVazio() {
        ResultadoPesquisa<Produto> resultado = pesquisar("xqzwvk", null);

        assertThat(resultado.aproximada()).isFalse();
        assertThat(resultado.pagina().totalItems()).isZero();
    }

    @Test
    void osDemaisFiltrosContinuamValendo() {
        assertThat(service.pesquisar(new FiltroProduto("narto", null, "TERROR", null, null, null, null), 0, 10)
                .pagina().pageItems()).isEmpty();
    }

    @Test
    void oMaisParecidoVemPrimeiro() {
        Long parecidoMenos = criar("Narita Volume Unico", "Aventura no aeroporto japonês", "Outro Autor");
        em.flush();
        em.clear();

        assertThat(ids(pesquisar("narutto", null))).startsWith(naruto).doesNotHaveDuplicates()
                .satisfies(lista -> assertThat(lista.indexOf(parecidoMenos)).isNotZero());
    }
}
