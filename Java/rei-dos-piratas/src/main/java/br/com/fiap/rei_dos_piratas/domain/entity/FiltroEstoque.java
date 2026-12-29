package br.com.fiap.rei_dos_piratas.domain.entity;

import br.com.fiap.rei_dos_piratas.domain.Enum.DirecaoOrdenacaoEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.OrdenacaoEstoqueEnum;
import jakarta.validation.Valid;

/**
 * Critérios da tela de estoque.
 *
 * @param produto     os mesmos critérios da pesquisa da loja
 * @param semEstoque  só com estoque zero
 * @param desativados troca os ativos pelos desativados
 * @param ordenarPor  nulo = a ordem do filtro de produto
 */
public record FiltroEstoque(@Valid FiltroProduto produto, boolean semEstoque, boolean desativados,
                            OrdenacaoEstoqueEnum ordenarPor, DirecaoOrdenacaoEnum direcao) {
}
