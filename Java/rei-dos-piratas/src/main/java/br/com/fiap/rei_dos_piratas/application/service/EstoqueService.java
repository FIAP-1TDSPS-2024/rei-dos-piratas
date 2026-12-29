package br.com.fiap.rei_dos_piratas.application.service;

import br.com.fiap.rei_dos_piratas.domain.entity.AjusteEstoque;
import br.com.fiap.rei_dos_piratas.domain.entity.Devolucao;
import br.com.fiap.rei_dos_piratas.domain.entity.FiltroEstoque;
import br.com.fiap.rei_dos_piratas.domain.entity.Page;
import br.com.fiap.rei_dos_piratas.domain.entity.Pedido;
import br.com.fiap.rei_dos_piratas.domain.entity.ProdutoEmEstoque;

/**
 * Único caminho para mudar o estoque de um produto já cadastrado. O banco soma e confere na mesma operação, então
 * mudanças ao mesmo tempo não se desfazem.
 */
public interface EstoqueService {
    /** Recusa o pedido com produto desativado ou sem estoque, antes de gravar qualquer coisa. A baixa confere de novo. */
    void conferirDisponibilidade(Pedido pedido);

    /** Baixa a venda, na transação do pedido já gravado. Sem estoque para algum item, nada é vendido. */
    void baixarVenda(Pedido pedido);

    /** Devolve as unidades de um pedido cancelado, na transação do cancelamento. */
    void devolverCancelamento(Pedido pedido);

    /** Volta para a venda os itens devolvidos, por decisão do funcionário, na transação que conclui a devolução. */
    void devolverItens(Devolucao devolucao);

    /** Soma (ou tira) unidades em nome do funcionário logado. Vale sobre o estoque do momento. */
    AjusteEstoque ajustar(Long produtoId, int ajuste);

    /**
     * Grava o valor digitado pelo funcionário logado, só se o estoque ainda for o que ele viu.
     *
     * @throws br.com.fiap.rei_dos_piratas.domain.exceptions.EstoqueDesatualizadoException se já é outro
     */
    AjusteEstoque definir(Long produtoId, int novo, int esperado);

    /** Produtos da tela de estoque, cada um com o último ajuste manual. */
    Page<ProdutoEmEstoque> pesquisar(FiltroEstoque filtro, int pageNumber, int pageSize);

    /** Estoque gravado agora. */
    int consultar(Long produtoId);
}
