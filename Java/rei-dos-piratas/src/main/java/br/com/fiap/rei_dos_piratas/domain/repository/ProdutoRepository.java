package br.com.fiap.rei_dos_piratas.domain.repository;

import br.com.fiap.rei_dos_piratas.domain.entity.SugestaoPesquisa;
import br.com.fiap.rei_dos_piratas.domain.entity.FiltroProduto;
import br.com.fiap.rei_dos_piratas.domain.entity.Page;
import br.com.fiap.rei_dos_piratas.domain.entity.Paginacao;
import br.com.fiap.rei_dos_piratas.domain.entity.Produto;

import java.util.List;

public interface ProdutoRepository {
    /** Só produtos ativos (fora das vendas não aparece na vitrine). */
    Page<Produto> pesquisar(FiltroProduto filtro, Paginacao paginacao);
    /** Só os desativados, para o funcionário poder reativar. */
    Page<Produto> pesquisarDesativados(FiltroProduto filtro, Paginacao paginacao);
    /** Como a pesquisa, mas aceita grafia parecida na busca e no autor. Vazia se o banco não tiver o recurso. */
    Page<Produto> pesquisarParecidos(FiltroProduto filtro, boolean ativos, Paginacao paginacao);
    /** Autores (sem repetir) de produtos ativos cujo nome contém o trecho, em ordem alfabética. */
    List<String> sugerirAutores(String trecho, int limite);
    /** Séries com produto ativo e todas as palavras no nome; as que começam pelo texto vêm antes. */
    List<SugestaoPesquisa> sugerirSeries(String trecho, int limite);
    /**
     * Produtos ativos com todas as palavras no nome; os que começam pelo texto vêm antes. Fica de fora o volume de uma
     * série que {@link #sugerirSeries} já traz para o mesmo texto.
     */
    List<SugestaoPesquisa> sugerirTitulos(String trecho, int limite);
    Produto findById(Long id);
    Produto create(Produto produto);
    Produto update(Produto produto);
}
