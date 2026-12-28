package br.com.fiap.rei_dos_piratas.interfaces.dto.negocio;

import br.com.fiap.rei_dos_piratas.domain.Enum.CondicaoEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.DirecaoOrdenacaoEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.OrdenacaoProdutoEnum;
import br.com.fiap.rei_dos_piratas.domain.entity.FiltroProduto;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Stream;

/** Formulário GET da pesquisa de produtos (cabeçalho e desativados). A validação é do domínio ({@link FiltroProduto}). */
@Data
public class ProdutoFiltroWebForm {

    private String busca;
    private String autor;
    /** Códigos; o parâmetro pode se repetir. */
    private List<String> genero;
    /** Id da série. */
    private Long serie;
    private BigDecimal precoMin;
    private BigDecimal precoMax;
    private CondicaoEnum condicao;
    private boolean emPromocao;
    private boolean emEstoque;
    private OrdenacaoProdutoEnum ordenarPor;
    private DirecaoOrdenacaoEnum direcao;

    public FiltroProduto toFiltro() {
        return new FiltroProduto(busca, autor, genero, precoMin, precoMax, condicao, emPromocao, emEstoque,
                ordenarPor, direcao, serie);
    }

    /** Filtros ligados no menu, sem contar a busca da barra nem a ordenação. */
    public long getQuantidade() {
        FiltroProduto filtro = toFiltro();
        return filtro.generos().size() + Stream.of(filtro.autor() != null, precoMin != null, precoMax != null,
                condicao != null, emPromocao, emEstoque, serie != null).filter(ligado -> ligado).count();
    }

    /** Algum critério reduz a lista (a ordenação sozinha não conta). */
    public boolean isFiltrando() {
        return toFiltro().busca() != null || getQuantidade() > 0;
    }
}
