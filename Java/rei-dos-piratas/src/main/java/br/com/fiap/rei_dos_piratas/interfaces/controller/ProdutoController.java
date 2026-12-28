package br.com.fiap.rei_dos_piratas.interfaces.controller;

import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.SugestaoPesquisaOutDto;
import br.com.fiap.rei_dos_piratas.domain.entity.ResultadoPesquisa;
import br.com.fiap.rei_dos_piratas.domain.entity.FiltroProduto;
import br.com.fiap.rei_dos_piratas.domain.entity.Page;
import br.com.fiap.rei_dos_piratas.domain.entity.Produto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.GeneroOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.ProdutoInDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.ProdutoOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.UrlPreassinadaOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.UploadImagemProdutoOutDto;

import java.util.List;

public interface ProdutoController {
    public ProdutoOutDto findById(Long id);
    ResultadoPesquisa<ProdutoOutDto> pesquisar(FiltroProduto filtro, int pageNumber, int pageSize);
    List<GeneroOutDto> listarGeneros();
    public ProdutoOutDto create(ProdutoInDto produto);
    public ProdutoOutDto update(ProdutoInDto produto);
    public void delete(Long id);
    void reativar(Long id);
    ResultadoPesquisa<ProdutoOutDto> listarDesativados(FiltroProduto filtro, int pageNumber, int pageSize);
    List<String> sugerirAutores(String trecho);
    List<SugestaoPesquisaOutDto> sugerirTitulos(String trecho);
    UploadImagemProdutoOutDto gerarUrlPreAssinadaUpload(String contentType);
    UrlPreassinadaOutDto gerarUrlPreAssinadaVisualizacao(String key);
}
