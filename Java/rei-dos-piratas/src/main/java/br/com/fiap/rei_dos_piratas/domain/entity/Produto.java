package br.com.fiap.rei_dos_piratas.domain.entity;

import br.com.fiap.rei_dos_piratas.domain.Enum.CategoriaEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.CondicaoEnum;
import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import jakarta.validation.constraints.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.validator.constraints.Length;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Data
@NoArgsConstructor
public class Produto {
    Long id;

    @NotBlank(message = "O nome do produto é obrigatório")
    @Length(min = 10, max = 150, message = "O nome do produto deve ter entre 10 e 150 caracteres")
    private String nome;

    @NotBlank(message = "A descrição do produto é obrigatória")
    @Length(min = 10, max = 500, message = "A descrição do produto deve ter entre 10 e 500 caracteres")
    private String descricao;

    @NotBlank(message = "O autor do produto é obrigatório")
    @Length(min = 3, max = 100, message = "O nome do autor deve ter entre 3 e 100 caracteres")
    private String autor;

    @NotNull(message = "A categoria do produto é obrigatória")
    private CategoriaEnum categoria;

    /** Todos os gêneros, incluindo o principal ({@code categoria}); nulo = não informado por quem chamou. */
    private List<Genero> generos;

    /** Opcional; nulo = sem série ou, antes de {@link #definirSerie}, não informada por quem chamou. */
    private Serie serie;

    /** Opcional, só com série. */
    @Min(value = 1, message = "O número do volume deve ser de 1 a 9999")
    @Max(value = 9999, message = "O número do volume deve ser de 1 a 9999")
    private Integer numeroVolume;

    @Length(max = 255, message = "A URL da imagem deve ter até 255 caracteres")
    private String enderecoImagem;

    @NotNull(message = "O preço do produto é obrigatório")
    @Digits(fraction = 2, integer = 6, message = "O preço deve ter até 8 dígitos com 2 após a vírgula")
    @DecimalMin(value = "0.0", inclusive = false, message = "O preço não pode ser zero ou negativo")
    private BigDecimal preco;

    @Digits(fraction = 2, integer = 6, message = "O preço original deve ter até 8 dígitos com 2 após a vírgula")
    @DecimalMin(value = "0.0", inclusive = false, message = "O preço original não pode ser zero ou negativo")
    private BigDecimal precoOriginal;

    @Min(value = 0, message = "O estoque não pode ser negativo")
    private int estoque;

    @Digits(fraction = 2, integer = 6, message = "A altura deve ter até 8 dígitos com 2 após a vírgula")
    @DecimalMin(value = "0.0", inclusive = false, message = "A altura não pode ser zero ou negativa")
    private BigDecimal altura;

    @Digits(fraction = 2, integer = 6, message = "A largura deve ter até 8 dígitos com 2 após a vírgula")
    @DecimalMin(value = "0.0", inclusive = false, message = "A largura não pode ser zero ou negativa")
    private BigDecimal largura;

    @Digits(fraction = 2, integer = 6, message = "A profundidade deve ter até 8 dígitos com 2 após a vírgula")
    @DecimalMin(value = "0.0", inclusive = false, message = "A profundidade não pode ser zero ou negativa")
    private BigDecimal profundidade;

    @Digits(fraction = 2, integer = 6, message = "O peso deve ter até 8 dígitos com 2 após a vírgula")
    @DecimalMin(value = "0.05", inclusive = false, message = "O peso não pode ser zero ou negativo")
    @DecimalMax(value = "20.0", inclusive = false, message = "O peso não pode ser maior que 20 quilos")
    private BigDecimal peso;

    @NotNull(message = "A condição do produto é obrigatória (NOVO ou USADO)")
    private CondicaoEnum condicao;

    private Funcionario funcionario;

    @NotNull(message = "O perfil fiscal do produto é obrigatório")
    private br.com.fiap.rei_dos_piratas.domain.entity.fiscal.InformacaoFiscal informacaoFiscal;

    /** Produto "excluído" fica inativo: sai das vendas novas, mas continua nos pedidos e devoluções. */
    private boolean ativo = true;

    public Produto(Long id, String nome, String descricao, String autor, CategoriaEnum categoria, String enderecoImagem,
                   BigDecimal preco, BigDecimal precoOriginal, int estoque, BigDecimal altura, BigDecimal largura,
                   BigDecimal profundidade, BigDecimal peso, CondicaoEnum condicao, Funcionario funcionario) {
        this(nome, descricao, autor, categoria, enderecoImagem, preco, precoOriginal, estoque, altura, largura,
                profundidade, peso, condicao, funcionario);
        this.id = id;
    }

    public Produto(String nome, String descricao, String autor, CategoriaEnum categoria, String enderecoImagem, BigDecimal preco, BigDecimal precoOriginal, int estoque, BigDecimal altura, BigDecimal largura, BigDecimal profundidade, BigDecimal peso, CondicaoEnum condicao, Funcionario funcionario) {
        this.nome = nome;
        this.descricao = descricao;
        this.autor = autor;
        this.categoria = categoria;
        this.enderecoImagem = enderecoImagem;
        this.preco = preco;
        this.precoOriginal = precoOriginal;
        this.estoque = estoque;
        this.altura = altura;
        this.largura = largura;
        this.peso = peso;
        this.profundidade = profundidade;
        this.condicao = condicao;
        this.funcionario = funcionario;
    }

    public Produto(Long id) {
        this.id = id;
    }

    public void desativar() {
        this.ativo = false;
    }

    public void reativar() {
        this.ativo = true;
    }

    /** Vendas novas (carrinho, pedido) só com produto ativo. */
    public void exigirDisponivel() {
        if (!ativo) {
            throw new RegraDeNegocioException(
                    "O produto " + nome + " não está mais disponível.");
        }
    }

    /** Nome e descrição normalizados (sem acento, minúsculos), gravados para a pesquisa. */
    public String textoBusca() {
        return TextoBusca.normalizar(nome + " " + descricao);
    }

    /** Autor normalizado, para filtrar e ordenar sem depender de acento ou maiúscula. */
    public String autorBusca() {
        return TextoBusca.normalizar(autor);
    }

    /**
     * Troca os códigos informados pelos gêneros cadastrados e garante que o principal ({@code categoria}) está
     * entre eles. Sem gêneros informados (nulo), o produto novo fica só com o principal, e a edição mantém os
     * atuais (cliente antigo da API que não conhece o campo não apaga os gêneros).
     *
     * @param atual produto já gravado, ou nulo no cadastro
     */
    public void definirGeneros(List<Genero> cadastrados, Produto atual) {
        Set<String> codigos = new HashSet<>();
        if (generos != null) {
            generos.forEach(genero -> codigos.add(genero == null ? null : genero.codigo()));
        } else if (atual != null && atual.generos != null) {
            atual.generos.forEach(genero -> codigos.add(genero.codigo()));
            if (atual.categoria != null) {
                // O principal pode ter sido trocado nesta edição
                codigos.remove(atual.categoria.name());
            }
        }
        codigos.add(categoria.name());

        List<Genero> escolhidos = cadastrados.stream().filter(genero -> codigos.contains(genero.codigo())).toList();
        if (escolhidos.size() != codigos.size()) {
            throw new RegraDeNegocioException("Há um gênero que não existe. Escolha gêneros cadastrados.");
        }
        this.generos = new ArrayList<>(escolhidos);
    }

    /**
     * Troca o id informado pela série cadastrada. Sem série informada (nula), a edição mantém a atual (cliente antigo
     * da API que não conhece o campo não a apaga); o id 0 tira o produto da série.
     *
     * @param atual produto já gravado, ou nulo no cadastro
     */
    public void definirSerie(List<Serie> cadastradas, Produto atual) {
        if (serie == null) {
            serie = atual == null ? null : atual.serie;
            numeroVolume = numeroVolume == null && atual != null ? atual.numeroVolume : numeroVolume;
        } else {
            Long id = serie.id();
            serie = Serie.SEM_SERIE.equals(id) ? null
                    : cadastradas.stream().filter(cadastrada -> cadastrada.id().equals(id)).findFirst()
                    .orElseThrow(Serie::inexistente);
        }
        if (serie == null && numeroVolume != null) {
            throw new RegraDeNegocioException(
                    "O número do volume só vale com uma série. Escolha a série ou deixe o volume em branco.");
        }
    }
}
