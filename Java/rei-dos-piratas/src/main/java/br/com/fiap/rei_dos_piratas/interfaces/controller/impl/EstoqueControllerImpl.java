package br.com.fiap.rei_dos_piratas.interfaces.controller.impl;

import br.com.fiap.rei_dos_piratas.application.service.EstoqueService;
import br.com.fiap.rei_dos_piratas.application.service.ProdutoService;
import br.com.fiap.rei_dos_piratas.domain.entity.FiltroEstoque;
import br.com.fiap.rei_dos_piratas.domain.entity.Page;
import br.com.fiap.rei_dos_piratas.domain.entity.AjusteEstoque;
import br.com.fiap.rei_dos_piratas.domain.entity.Produto;
import br.com.fiap.rei_dos_piratas.domain.entity.ProdutoEmEstoque;
import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import br.com.fiap.rei_dos_piratas.interfaces.controller.EstoqueController;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.AjusteEstoqueOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.EstoqueInDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.ItemEstoqueOutDto;

import java.time.ZoneId;

public class EstoqueControllerImpl implements EstoqueController {
    private static final ZoneId FUSO_LOJA = ZoneId.of("America/Sao_Paulo");

    private final EstoqueService service;
    private final ProdutoService produtos;

    public EstoqueControllerImpl(EstoqueService service, ProdutoService produtos) {
        this.service = service;
        this.produtos = produtos;
    }

    @Override
    public Page<ItemEstoqueOutDto> pesquisar(FiltroEstoque filtro, int pageNumber, int pageSize) {
        return this.service.pesquisar(filtro, pageNumber, pageSize).map(this::paraDto);
    }

    @Override
    public AjusteEstoqueOutDto atualizar(EstoqueInDto mudanca) {
        boolean diferenca = mudanca.ajuste() != null && mudanca.estoque() == null && mudanca.estoqueEsperado() == null;
        boolean valor = mudanca.ajuste() == null && mudanca.estoque() != null && mudanca.estoqueEsperado() != null;
        if (mudanca.produtoId() == null || !(diferenca || valor)) {
            throw new RegraDeNegocioException("Informe o produto e uma mudança só: a diferença (ajuste) ou o estoque novo "
                    + "junto com o que estava na tela (estoque e estoque_esperado).");
        }
        return paraDto(diferenca ? this.service.ajustar(mudanca.produtoId(), mudanca.ajuste())
                : this.service.definir(mudanca.produtoId(), mudanca.estoque(), mudanca.estoqueEsperado()));
    }

    @Override
    public int consultar(Long produtoId) {
        return this.service.consultar(produtoId);
    }

    private ItemEstoqueOutDto paraDto(ProdutoEmEstoque item) {
        Produto produto = item.produto();
        return new ItemEstoqueOutDto(produto.getId(), produto.getNome(),
                produto.getSerie() == null ? null : produto.getSerie().nome(), produto.getNumeroVolume(),
                produto.getCondicao(), produto.getPreco(), produto.isAtivo(),
                this.produtos.urlDaImagem(produto.getEnderecoImagem()), produto.getEstoque(),
                item.ultimoAjuste() == null ? null : paraDto(item.ultimoAjuste()));
    }

    private static AjusteEstoqueOutDto paraDto(AjusteEstoque ajuste) {
        return new AjusteEstoqueOutDto(ajuste.produtoId(), ajuste.anterior(), ajuste.atual(), ajuste.funcionario(),
                ajuste.data() == null ? null : ajuste.data().atZone(FUSO_LOJA).toOffsetDateTime());
    }
}
