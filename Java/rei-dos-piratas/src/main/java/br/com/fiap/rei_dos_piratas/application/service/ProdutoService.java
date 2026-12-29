package br.com.fiap.rei_dos_piratas.application.service;

import br.com.fiap.rei_dos_piratas.domain.entity.SugestaoPesquisa;
import br.com.fiap.rei_dos_piratas.domain.entity.ResultadoPesquisa;
import br.com.fiap.rei_dos_piratas.domain.entity.FiltroProduto;
import br.com.fiap.rei_dos_piratas.domain.entity.Genero;
import br.com.fiap.rei_dos_piratas.domain.entity.Page;
import br.com.fiap.rei_dos_piratas.domain.entity.Produto;

import java.util.List;

public interface ProdutoService {
    Produto findById(Long id);
    /** Pesquisa na vitrine (só ativos); filtro vazio lista todos. */
    ResultadoPesquisa<Produto> pesquisar(FiltroProduto filtro, int pageNumber, int pageSize);
    List<Genero> listarGeneros();
    Produto create(Produto produto);
    Produto update(Produto produto);
    void delete(Long id);
    void reativar(Long id);
    ResultadoPesquisa<Produto> listarDesativados(FiltroProduto filtro, int pageNumber, int pageSize);
    /** Autores para completar o que está sendo digitado; trecho curto demais não sugere nada. */
    List<String> sugerirAutores(String trecho);
    /** Até 8 produtos ativos para completar a barra de pesquisa. */
    List<SugestaoPesquisa> sugerirTitulos(String trecho);
    UrlUploadGerada gerarUrlPreAssinadaUpload(String contentType);
    /** URL pública de uma imagem de produto; key fora das imagens de produto é recusada. */
    String urlPublicaDaImagem(String key);
    /** URL para exibir a imagem gravada no produto: URL pública da chave, URL antiga como está ou nulo. */
    String urlDaImagem(String enderecoImagem);
}
