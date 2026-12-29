package br.com.fiap.rei_dos_piratas.integration;

import br.com.fiap.rei_dos_piratas.domain.repository.SerieRepository;
import br.com.fiap.rei_dos_piratas.domain.entity.Serie;
import br.com.fiap.rei_dos_piratas.domain.entity.SugestaoPesquisa;
import br.com.fiap.rei_dos_piratas.domain.Enum.CategoriaEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.CondicaoEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.DirecaoOrdenacaoEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.OrdenacaoProdutoEnum;
import br.com.fiap.rei_dos_piratas.domain.entity.FiltroProduto;
import br.com.fiap.rei_dos_piratas.domain.entity.Funcionario;
import br.com.fiap.rei_dos_piratas.domain.entity.Genero;
import br.com.fiap.rei_dos_piratas.domain.entity.Page;
import br.com.fiap.rei_dos_piratas.domain.entity.Paginacao;
import br.com.fiap.rei_dos_piratas.domain.entity.Produto;
import br.com.fiap.rei_dos_piratas.domain.repository.FuncionarioRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.GeneroRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.InformacaoFiscalRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.ProdutoRepository;
import jakarta.persistence.EntityManager;
import org.hibernate.Session;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.EncodedResource;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static br.com.fiap.rei_dos_piratas.domain.Enum.DirecaoOrdenacaoEnum.ASC;
import static br.com.fiap.rei_dos_piratas.domain.Enum.DirecaoOrdenacaoEnum.DESC;
import static org.assertj.core.api.Assertions.assertThat;

/** Pesquisa da vitrine com persistência real (H2 + Flyway). O autor "Zz..." isola os produtos do teste. */
@SpringBootTest
@Transactional
class ProdutoPesquisaIntegrationTest {

    @Autowired ProdutoRepository produtos;
    @Autowired GeneroRepository generos;
    @Autowired SerieRepository series;
    @Autowired InformacaoFiscalRepository perfis;
    @Autowired FuncionarioRepository funcionarios;
    @Autowired EntityManager em;

    private Produto edicaoEspecial;
    private Produto romance;
    private Produto desconto;

    @BeforeEach
    void catalogo() {
        edicaoEspecial = criar("Zzpesquisa Edição Especial", "Mangá de piratas, volume único", "Zzélia Çouto", "50.00",
                CategoriaEnum.AVENTURA, "ACAO");
        romance = criar("Zzpesquisa Coração Partido", "Uma história com ação e drama", "Zzbruno Lima", "20.00",
                CategoriaEnum.DRAMA);
        desconto = criar("Zzpesquisa Box 100% Colecionador", "Caixa com volumes_raros", "Zzana Souza", "80.00",
                CategoriaEnum.ACAO, "TERROR");
        limpar();
    }

    private Produto criar(String nome, String descricao, String autor, String preco, CategoriaEnum principal, String... outros) {
        Funcionario funcionario = funcionarios.findById(1L);
        Produto produto = new Produto(nome, descricao, autor, principal,
                "https://example.com/manga.jpg", new BigDecimal(preco), new BigDecimal(preco), 5, null, null, null,
                new BigDecimal("0.30"), CondicaoEnum.NOVO, funcionario);
        produto.setInformacaoFiscal(perfis.listarTodos().getFirst());
        produto.setGeneros(Arrays.stream(outros).map(Genero::valueOf).toList());
        produto.definirGeneros(generos.listAll(), null);
        return produtos.create(produto);
    }

    private void limpar() {
        em.flush();
        em.clear();
    }

    private static BigDecimal valor(String texto) {
        return texto == null ? null : new BigDecimal(texto);
    }

    private List<Long> pesquisar(String busca, String autor, String genero, String min, String max) {
        return ids(new FiltroProduto(busca, autor, genero, valor(min), valor(max), null, null));
    }

    private List<Long> ids(FiltroProduto filtro) {
        return produtos.pesquisar(filtro, new Paginacao(0, 100)).pageItems().stream().map(Produto::getId).toList();
    }

    private List<Long> ordenados(OrdenacaoProdutoEnum ordem, DirecaoOrdenacaoEnum direcao) {
        return ids(new FiltroProduto("zzpesquisa", null, null, null, null, ordem, direcao));
    }

    @Test
    void buscaNoNomeSemDependerDeAcentoOuMaiuscula() {
        assertThat(pesquisar("EDICAO", "zz", null, null, null)).containsExactly(edicaoEspecial.getId());
        assertThat(pesquisar("coração", "zz", null, null, null)).containsExactly(romance.getId());
    }

    @Test
    void buscaNaDescricaoEPorTrechoDaPalavra() {
        assertThat(pesquisar("pirat", "zz", null, null, null)).containsExactly(edicaoEspecial.getId());
    }

    @Test
    void todasAsPalavrasPrecisamAparecerNoNomeOuNaDescricaoEmQualquerOrdem() {
        assertThat(pesquisar("piratas zzpesquisa", null, null, null, null)).containsExactly(edicaoEspecial.getId());
        assertThat(pesquisar("piratas drama", "zz", null, null, null)).isEmpty();
    }

    @Test
    void curingasDoLikeSaoTextoComum() {
        assertThat(pesquisar("100%", "zz", null, null, null)).containsExactly(desconto.getId());
        assertThat(pesquisar("volumes_raros", "zz", null, null, null)).containsExactly(desconto.getId());
        assertThat(pesquisar("%%", "zz", null, null, null)).isEmpty();
        assertThat(pesquisar("zz_esquisa", null, null, null, null)).isEmpty();
        assertThat(pesquisar("zz\\", null, null, null, null)).isEmpty();
    }

    @Test
    void filtraPorTrechoDoAutorSemAcento() {
        assertThat(pesquisar(null, "zzelia couto", null, null, null)).containsExactly(edicaoEspecial.getId());
    }

    @Test
    void filtraPorQualquerGeneroDoProdutoENaoSoPeloPrincipal() {
        assertThat(pesquisar("zzpesquisa", null, "ACAO", null, null))
                .containsExactly(edicaoEspecial.getId(), desconto.getId());
        assertThat(pesquisar("zzpesquisa", null, "TERROR", null, null)).containsExactly(desconto.getId());
    }

    @Test
    void faixaDePrecoIncluiOsLimites() {
        assertThat(pesquisar("zzpesquisa", null, null, "20", "50"))
                .containsExactly(edicaoEspecial.getId(), romance.getId());
        assertThat(pesquisar("zzpesquisa", null, null, "50.01", null)).containsExactly(desconto.getId());
        assertThat(pesquisar("zzpesquisa", null, null, null, "19.99")).isEmpty();
    }

    @Test
    void combinaTodosOsFiltros() {
        assertThat(pesquisar("especial", "couto", "ACAO", "40", "60")).containsExactly(edicaoEspecial.getId());
        assertThat(pesquisar("especial", "couto", "ACAO", "60", "70")).isEmpty();
    }

    @Test
    void ordenaPorPrecoAutorEGeneroNosDoisSentidos() {
        Long a = edicaoEspecial.getId(), b = romance.getId(), c = desconto.getId();

        assertThat(ordenados(OrdenacaoProdutoEnum.PRECO, ASC)).containsExactly(b, a, c);
        assertThat(ordenados(OrdenacaoProdutoEnum.PRECO, DESC)).containsExactly(c, a, b);
        assertThat(ordenados(OrdenacaoProdutoEnum.AUTOR, ASC)).containsExactly(c, b, a);
        assertThat(ordenados(OrdenacaoProdutoEnum.AUTOR, DESC)).containsExactly(a, b, c);
        assertThat(ordenados(OrdenacaoProdutoEnum.GENERO, ASC)).containsExactly(c, a, b);
        assertThat(ordenados(OrdenacaoProdutoEnum.GENERO, DESC)).containsExactly(b, a, c);
    }

    @Test
    void paginasDePrecosIguaisNaoRepetemNemPerdemProduto() {
        for (int i = 10; i < 17; i++) {
            criar("Zzempate número " + i, "Produto com preço repetido", "Zzempate", "10.00", CategoriaEnum.DRAMA);
        }
        limpar();
        FiltroProduto filtro = new FiltroProduto("zzempate", null, null, null, null, OrdenacaoProdutoEnum.PRECO, null);

        List<Long> vistos = new ArrayList<>();
        for (int pagina = 0; pagina < 4; pagina++) {
            Page<Produto> resultado = produtos.pesquisar(filtro, new Paginacao(pagina, 2));
            assertThat(resultado.numberOfPages()).isEqualTo(4);
            resultado.pageItems().forEach(produto -> vistos.add(produto.getId()));
        }

        assertThat(vistos).hasSize(7).doesNotHaveDuplicates();
    }

    private List<Long> filtrar(List<String> generosPedidos, CondicaoEnum condicao, boolean emPromocao, boolean emEstoque) {
        return ids(new FiltroProduto("zzpesquisa", null, generosPedidos, null, null, condicao, emPromocao, emEstoque, null, null));
    }

    private void alterar(Produto alvo, java.util.function.Consumer<Produto> mudanca) {
        Produto produto = produtos.findById(alvo.getId());
        mudanca.accept(produto);
        produtos.update(produto);
        limpar();
    }

    @Test
    void variosGenerosTrazemQuemTemPeloMenosUmSemRepetir() {
        assertThat(filtrar(List.of("TERROR", "ACAO", "AVENTURA"), null, false, false))
                .containsExactly(edicaoEspecial.getId(), desconto.getId());
        assertThat(produtos.pesquisar(new FiltroProduto("zzpesquisa", null, List.of("ACAO", "AVENTURA"), null, null, null,
                false, false, OrdenacaoProdutoEnum.PRECO, DESC), new Paginacao(0, 1)).totalItems()).isEqualTo(2);
    }

    @Test
    void filtraPorCondicaoPromocaoEEstoque() {
        alterar(romance, p -> p.setCondicao(CondicaoEnum.USADO));
        alterar(desconto, p -> p.setPrecoOriginal(new BigDecimal("99.90")));
        // A edição do produto não muda o estoque
        produtos.ajustarEstoque(edicaoEspecial.getId(), -edicaoEspecial.getEstoque());

        assertThat(filtrar(null, CondicaoEnum.USADO, false, false)).containsExactly(romance.getId());
        assertThat(filtrar(null, null, true, false)).containsExactly(desconto.getId());
        assertThat(filtrar(null, null, false, true)).containsExactly(romance.getId(), desconto.getId());
    }

    @Test
    void paginaInformaOTotalDeProdutos() {
        assertThat(produtos.pesquisar(new FiltroProduto("zzpesquisa", null, null, null, null, null, null),
                new Paginacao(0, 2)).totalItems()).isEqualTo(3);
    }

    @Test
    void desativadosSaoPesquisadosComOsMesmosFiltrosEOrdem() {
        alterar(romance, Produto::desativar);
        alterar(desconto, Produto::desativar);

        assertThat(produtos.pesquisarDesativados(new FiltroProduto("zzpesquisa", null, null, null, null,
                OrdenacaoProdutoEnum.PRECO, DESC), new Paginacao(0, 10)).pageItems()).extracting(Produto::getId)
                .containsExactly(desconto.getId(), romance.getId());
        assertThat(produtos.pesquisarDesativados(new FiltroProduto("coracao", "bruno", "DRAMA", null, null, null, null),
                new Paginacao(0, 10)).pageItems()).extracting(Produto::getId).containsExactly(romance.getId());
    }

    @Test
    void sugereAutoresDeProdutosAtivosSemRepetirEmOrdem() {
        criar("Zzpesquisa Outro Volume", "Mais um volume da coleção", "ZZÉLIA ÇOUTO", "10.00", CategoriaEnum.ACAO);
        alterar(romance, Produto::desativar);

        assertThat(produtos.sugerirAutores("Zzé", 10)).hasSize(1).first().asString().startsWithIgnoringCase("zzélia");
        assertThat(produtos.sugerirAutores("zz", 10)).hasSize(2).first().isEqualTo("Zzana Souza");
        assertThat(produtos.sugerirAutores("zz", 1)).containsExactly("Zzana Souza");
        assertThat(produtos.sugerirAutores("%", 10)).isEmpty();
    }

    private List<Long> titulos(String trecho, int limite) {
        return produtos.sugerirTitulos(trecho, limite).stream().map(SugestaoPesquisa::id).toList();
    }

    @Test
    void sugereTitulosPeloNomeENaoPelaDescricao() {
        assertThat(produtos.sugerirTitulos("EDIÇÃO zzpesq", 8))
                .containsExactly(SugestaoPesquisa.produto(edicaoEspecial.getId(), "Zzpesquisa Edição Especial"));
        assertThat(titulos("zzpesquisa piratas", 8)).isEmpty();
        assertThat(titulos("100%", 8)).contains(desconto.getId());
        assertThat(titulos("zzpesquisa _", 8)).isEmpty();
    }

    @Test
    void sugereAntesQuemComecaPeloTextoEDepoisOsNomesMaisCurtos() {
        Long volume10 = criar("Zzserie Volume 10", "Décimo volume", "Zzautor", "10.00", CategoriaEnum.ACAO).getId();
        Long volume2 = criar("Zzserie Volume 2", "Segundo volume", "Zzautor", "10.00", CategoriaEnum.ACAO).getId();
        Long outro = criar("O Zzserie", "O nome começa por outra palavra", "Zzautor", "10.00", CategoriaEnum.ACAO).getId();
        limpar();

        assertThat(titulos("zzserie", 8)).containsExactly(volume2, volume10, outro);
        assertThat(titulos("zzserie", 2)).containsExactly(volume2, volume10);
    }

    /** Volumes 10, 2 e um sem número, nessa ordem de cadastro. */
    private Serie serieComVolumes() {
        Serie serie = series.salvar(new Serie(null, "Zzsérie Ninja"));
        for (Integer volume : new Integer[]{null, 10, 2}) {
            Produto produto = criar("Zzsérie Ninja Volume " + volume, "Volume da série", "Zzautor", "10.00", CategoriaEnum.ACAO);
            alterar(produto, p -> { p.setSerie(serie); p.setNumeroVolume(volume); });
        }
        return serie;
    }

    private List<Produto> daSerie(Serie serie, OrdenacaoProdutoEnum ordem) {
        return produtos.pesquisar(new FiltroProduto(null, null, null, null, null, null, false, false, ordem, null, serie.id()),
                new Paginacao(0, 10)).pageItems();
    }

    @Test
    void filtroPorSerieTrazOsVolumesEmOrdem() {
        Serie serie = serieComVolumes();

        assertThat(daSerie(serie, null)).extracting(Produto::getNumeroVolume).containsExactly(2, 10, null);
        assertThat(daSerie(serie, null)).extracting(Produto::getSerie).containsOnly(serie);
        assertThat(daSerie(serie, OrdenacaoProdutoEnum.PRECO)).hasSize(3);
    }

    @Test
    void autocompleteTrazASerieNoLugarDosVolumesEOVolumeQuandoOTextoPede() {
        Serie serie = serieComVolumes();

        assertThat(produtos.sugerirSeries("zzserie", 8)).containsExactly(SugestaoPesquisa.serie(serie.id(), "Zzsérie Ninja"));
        assertThat(titulos("zzserie", 8)).isEmpty();
        assertThat(produtos.sugerirSeries("zzserie 10", 8)).isEmpty();
        assertThat(produtos.sugerirTitulos("zzserie 10", 8)).extracting(SugestaoPesquisa::nome).containsExactly("Zzsérie Ninja Volume 10");
    }

    @Test
    void serieSemProdutoAtivoNaoESugerida() {
        series.salvar(new Serie(null, "Zzvazia"));
        Serie serie = serieComVolumes();
        daSerie(serie, null).forEach(volume -> alterar(volume, Produto::desativar));

        assertThat(produtos.sugerirSeries("zz", 8)).isEmpty();
    }

    @Test
    void naoSugereProdutoDesativado() {
        alterar(romance, Produto::desativar);

        assertThat(titulos("zzpesquisa", 8)).containsExactlyInAnyOrder(edicaoEspecial.getId(), desconto.getId());
    }

    @Test
    void generoCadastradoFicaDisponivelParaOProdutoEParaAPesquisa() {
        generos.salvar(Genero.novo("Zzgênero Novo"));
        Produto produto = criar("Zzgenero volume único", "Produto do gênero novo", "Zzgenero", "10.00", CategoriaEnum.ACAO, "ZZGENERO_NOVO");
        limpar();

        assertThat(pesquisar(null, null, "zzgenero_novo", null, null)).containsExactly(produto.getId());
        Genero gravado = generos.listAll().stream().filter(g -> g.codigo().equals("ZZGENERO_NOVO")).findFirst().orElseThrow();
        generos.salvar(gravado.renomear("Zzgênero Renomeado"));
        limpar();
        assertThat(produtos.findById(produto.getId()).getGeneros()).extracting(Genero::nome).contains("Zzgênero Renomeado");
    }

    @Test
    void produtoDesativadoNaoAparece() {
        Produto produto = produtos.findById(romance.getId());
        produto.desativar();
        produtos.update(produto);
        limpar();

        assertThat(pesquisar("coracao", "zz", null, null, null)).isEmpty();
    }

    @Test
    void editarOProdutoAtualizaOTextoDaPesquisaEOsGeneros() {
        Produto produto = produtos.findById(romance.getId());
        produto.setNome("Zzpesquisa Título Trocado");
        produto.setGeneros(List.of(Genero.valueOf("COMEDIA")));
        produto.definirGeneros(generos.listAll(), produto);
        produtos.update(produto);
        limpar();

        assertThat(pesquisar("coracao", "zz", null, null, null)).isEmpty();
        assertThat(pesquisar("titulo", "zz", "COMEDIA", null, null)).containsExactly(romance.getId());
        assertThat(produtos.findById(romance.getId()).getGeneros()).extracting(Genero::codigo)
                .containsExactly("COMEDIA", "DRAMA");
    }

    @Test
    void produtoLidoTrazOsGenerosComNome() {
        assertThat(produtos.findById(edicaoEspecial.getId()).getGeneros()).extracting(Genero::nome)
                .containsExactly("Ação", "Aventura");
    }

    @Test
    void todaCategoriaTemUmGeneroCadastrado() {
        assertThat(generos.listAll()).extracting(Genero::codigo)
                .contains(Arrays.stream(CategoriaEnum.values()).map(Enum::name).toArray(String[]::new));
    }

    @Test
    void backfillPreencheProdutoAntigoIgualAoDominioEPodeRodarDeNovo() {
        Long id = edicaoEspecial.getId();
        em.createNativeQuery("DELETE FROM PRODUTO_GENERO WHERE produto_id = " + id).executeUpdate();
        em.createNativeQuery("UPDATE PRODUTOS SET texto_busca = '', autor_busca = '' WHERE id = " + id).executeUpdate();

        em.unwrap(Session.class).doWork(conexao -> {
            for (int vez = 0; vez < 2; vez++) {
                for (String script : List.of("V63__backfill_generos.SQL", "V65__backfill_produtos_texto_busca.SQL")) {
                    ScriptUtils.executeSqlScript(conexao,
                            new EncodedResource(new ClassPathResource("db.migracao/" + script), StandardCharsets.UTF_8));
                }
            }
        });
        em.clear();

        Object[] linha = (Object[]) em.createNativeQuery(
                "SELECT texto_busca, autor_busca FROM PRODUTOS WHERE id = " + id).getSingleResult();
        assertThat(linha).containsExactly(edicaoEspecial.textoBusca(), edicaoEspecial.autorBusca());
        assertThat(produtos.findById(id).getGeneros()).extracting(Genero::codigo).containsExactly("AVENTURA");
    }
}
