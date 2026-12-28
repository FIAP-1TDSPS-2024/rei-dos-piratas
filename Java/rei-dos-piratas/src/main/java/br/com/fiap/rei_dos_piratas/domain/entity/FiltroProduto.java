package br.com.fiap.rei_dos_piratas.domain.entity;

import br.com.fiap.rei_dos_piratas.domain.Enum.CondicaoEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.DirecaoOrdenacaoEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.OrdenacaoProdutoEnum;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Critérios da pesquisa de produtos; todos opcionais e combinados com E. Texto em branco conta como não informado.
 *
 * @param busca      palavras que precisam aparecer no nome ou na descrição
 * @param autor      trecho do nome do autor
 * @param generos    códigos: basta o produto ter um deles
 * @param emPromocao só com preço original acima do preço cobrado
 * @param emEstoque  só com estoque
 * @param ordenarPor nulo = ordem de cadastro ou, com {@code serie}, ordem dos volumes
 * @param serie      id da série
 */
public record FiltroProduto(
        @Size(min = 2, max = 100, message = "A busca deve ter entre 2 e 100 caracteres")
        String busca,
        @Size(max = 100, message = "O autor deve ter até 100 caracteres")
        String autor,
        List<String> generos,
        @DecimalMin(value = "0", message = "O preço mínimo não pode ser negativo")
        @Digits(integer = 6, fraction = 2, message = "O preço mínimo deve ter até 8 dígitos com 2 após a vírgula")
        BigDecimal precoMin,
        @DecimalMin(value = "0", message = "O preço máximo não pode ser negativo")
        @Digits(integer = 6, fraction = 2, message = "O preço máximo deve ter até 8 dígitos com 2 após a vírgula")
        BigDecimal precoMax,
        CondicaoEnum condicao,
        boolean emPromocao,
        boolean emEstoque,
        OrdenacaoProdutoEnum ordenarPor,
        DirecaoOrdenacaoEnum direcao,
        Long serie) {

    public FiltroProduto {
        busca = textoOuNulo(busca);
        autor = textoOuNulo(autor);
        generos = generos == null ? List.of() : generos.stream().map(FiltroProduto::textoOuNulo).filter(Objects::nonNull)
                .map(codigo -> codigo.toUpperCase(Locale.ROOT)).distinct().toList();
        direcao = direcao == null ? DirecaoOrdenacaoEnum.ASC : direcao;
    }

    /** Sem série. */
    public FiltroProduto(String busca, String autor, List<String> generos, BigDecimal precoMin, BigDecimal precoMax,
                         CondicaoEnum condicao, boolean emPromocao, boolean emEstoque,
                         OrdenacaoProdutoEnum ordenarPor, DirecaoOrdenacaoEnum direcao) {
        this(busca, autor, generos, precoMin, precoMax, condicao, emPromocao, emEstoque, ordenarPor, direcao, null);
    }

    /** Sem condição, promoção, estoque e série. */
    public FiltroProduto(String busca, String autor, String genero, BigDecimal precoMin, BigDecimal precoMax,
                         OrdenacaoProdutoEnum ordenarPor, DirecaoOrdenacaoEnum direcao) {
        this(busca, autor, genero == null ? null : List.of(genero), precoMin, precoMax, null, false, false,
                ordenarPor, direcao);
    }

    public static FiltroProduto vazio() {
        return new FiltroProduto(null, null, null, null, null, null, null);
    }

    /** Tem texto digitado, em que cabe erro de digitação. */
    public boolean temTexto() {
        return busca != null || autor != null;
    }

    @AssertTrue(message = "O preço mínimo não pode ser maior que o preço máximo")
    public boolean isFaixaDePreco() {
        return precoMin == null || precoMax == null || precoMin.compareTo(precoMax) <= 0;
    }

    private static String textoOuNulo(String texto) {
        return texto == null || texto.isBlank() ? null : texto.trim();
    }
}
