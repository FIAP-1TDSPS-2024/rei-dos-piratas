package br.com.fiap.rei_dos_piratas.interfaces.dto.negocio;

import br.com.fiap.rei_dos_piratas.domain.Enum.CondicaoEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.DirecaoOrdenacaoEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.OrdenacaoEstoqueEnum;
import br.com.fiap.rei_dos_piratas.domain.entity.FiltroEstoque;
import br.com.fiap.rei_dos_piratas.domain.entity.FiltroProduto;
import lombok.Data;

/** Formulário GET da tela de estoque. A validação é do domínio. */
@Data
public class EstoqueFiltroWebForm {
    private String busca;
    private Long serie;
    private CondicaoEnum condicao;
    private boolean semEstoque;
    private boolean desativados;
    private OrdenacaoEstoqueEnum ordenarPor;
    private DirecaoOrdenacaoEnum direcao = DirecaoOrdenacaoEnum.ASC;

    public FiltroEstoque toFiltro() {
        return new FiltroEstoque(new FiltroProduto(busca, null, null, null, null, condicao, false, false, null, null, serie),
                semEstoque, desativados, ordenarPor, direcao);
    }

    /** Algum critério reduz a lista (a ordenação sozinha não conta). */
    public boolean isFiltrando() {
        return toFiltro().produto().busca() != null || serie != null || condicao != null || semEstoque || desativados;
    }
}
