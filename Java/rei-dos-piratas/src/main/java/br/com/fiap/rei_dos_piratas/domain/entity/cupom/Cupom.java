package br.com.fiap.rei_dos_piratas.domain.entity.cupom;

import br.com.fiap.rei_dos_piratas.domain.Enum.AlvoDescontoEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.TipoDescontoEnum;
import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.TreeSet;
import java.util.stream.IntStream;

/**
 * Cupom de desconto. Raiz do agregado: contém os grupos de condições (OU entre grupos, E dentro do grupo).
 * <p>
 * O desconto incide sobre os itens elegíveis ({@link AlvoDescontoEnum#ITENS}, rateado entre eles) ou sobre o frete
 * ({@link AlvoDescontoEnum#FRETE}), nunca sobre os dois. {@code usos} é só leitura aqui: o contador é reservado
 * de forma atômica pelo repositório.
 */
@Getter
public class Cupom {
    public static final String NAO_SE_APLICA = "O cupom não se aplica a este pedido.";
    private static final BigDecimal CEM = new BigDecimal("100");

    private final Long id;

    @NotBlank(message = "O código do cupom é obrigatório")
    @Pattern(regexp = "^[A-Z0-9_-]{3,40}$",
            message = "O código do cupom deve ter de 3 a 40 letras, números, hífen ou sublinhado")
    private final String codigo;

    @Size(max = 200, message = "A descrição do cupom deve ter até 200 caracteres")
    private final String descricao;

    @NotNull(message = "Informe se o desconto é nos itens ou no frete")
    private final AlvoDescontoEnum alvo;

    @NotNull(message = "Informe se o desconto é percentual ou em valor fixo")
    private final TipoDescontoEnum tipoDesconto;

    @NotNull(message = "O valor do desconto é obrigatório")
    @DecimalMin(value = "0.0", inclusive = false, message = "O valor do desconto deve ser maior que zero")
    @Digits(integer = 8, fraction = 2, message = "O valor do desconto deve ter até 10 dígitos com 2 após a vírgula")
    private final BigDecimal valor;

    @DecimalMin(value = "0.0", inclusive = false, message = "O teto de desconto deve ser maior que zero")
    @Digits(integer = 8, fraction = 2, message = "O teto de desconto deve ter até 10 dígitos com 2 após a vírgula")
    private final BigDecimal valorMaximoDesconto;

    @NotNull(message = "O início da validade é obrigatório")
    private final Instant validoDe;

    @NotNull(message = "O fim da validade é obrigatório")
    private final Instant validoAte;

    @Min(value = 1, message = "O limite de usos deve ser pelo menos 1")
    private final Integer limiteUsos;

    @Min(value = 0, message = "Os usos do cupom não podem ser negativos")
    private final int usos;

    @Min(value = 1, message = "O limite de usos por cliente deve ser pelo menos 1")
    private final Integer limiteUsosPorCliente;

    private boolean ativo;

    @NotNull(message = "O funcionário que criou o cupom é obrigatório")
    private final Long funcionarioId;

    @NotNull(message = "A data de criação do cupom é obrigatória")
    private final Instant criadoEm;

    private final List<GrupoRegraCupom> grupos;

    @Builder(toBuilder = true)
    public Cupom(Long id, String codigo, String descricao, AlvoDescontoEnum alvo, TipoDescontoEnum tipoDesconto,
                 BigDecimal valor, BigDecimal valorMaximoDesconto, Instant validoDe, Instant validoAte,
                 Integer limiteUsos, int usos, Integer limiteUsosPorCliente, boolean ativo, Long funcionarioId,
                 Instant criadoEm, List<GrupoRegraCupom> grupos) {
        this.id = id;
        this.codigo = normalizarCodigo(codigo);
        this.descricao = descricao;
        this.alvo = alvo;
        this.tipoDesconto = tipoDesconto;
        this.valor = valor;
        this.valorMaximoDesconto = valorMaximoDesconto;
        this.validoDe = validoDe;
        this.validoAte = validoAte;
        this.limiteUsos = limiteUsos;
        this.usos = usos;
        this.limiteUsosPorCliente = limiteUsosPorCliente;
        this.ativo = ativo;
        this.funcionarioId = funcionarioId;
        this.criadoEm = criadoEm;
        this.grupos = grupos == null ? List.of() : List.copyOf(grupos);
    }

    /** Maiúsculas e sem espaços: é assim que o código é gravado e procurado. */
    public static String normalizarCodigo(String codigo) {
        return codigo == null ? null : codigo.replaceAll("\\s+", "").toUpperCase(Locale.ROOT);
    }

    @AssertTrue(message = "O desconto percentual deve ser de até 100%")
    public boolean isPercentualAte100() {
        return tipoDesconto != TipoDescontoEnum.PERCENTUAL || valor == null || valor.compareTo(CEM) <= 0;
    }

    @AssertTrue(message = "O teto de desconto só vale para cupom percentual")
    public boolean isTetoSoNoPercentual() {
        return valorMaximoDesconto == null || tipoDesconto != TipoDescontoEnum.VALOR_FIXO;
    }

    @AssertTrue(message = "O fim da validade deve ser depois do início")
    public boolean isPeriodoValido() {
        return validoDe == null || validoAte == null || validoAte.isAfter(validoDe);
    }

    @AssertTrue(message = "Os usos do cupom não podem passar do limite")
    public boolean isUsosDentroDoLimite() {
        return limiteUsos == null || usos <= limiteUsos;
    }

    public boolean esgotado() {
        return limiteUsos != null && usos >= limiteUsos;
    }

    /** Ativo, dentro da validade ({@code validoDe} incluído, {@code validoAte} excluído) e não esgotado. */
    public void exigirValidoEm(Instant agora) {
        if (!ativo) {
            throw new RegraDeNegocioException("O cupom não está ativo.");
        }
        if (agora.isBefore(validoDe)) {
            throw new RegraDeNegocioException("O cupom ainda não está valendo.");
        }
        if (!agora.isBefore(validoAte)) {
            throw new RegraDeNegocioException("O cupom expirou.");
        }
        if (esgotado()) {
            throw new RegraDeNegocioException("O cupom esgotou.");
        }
    }

    /** Desconto sobre a base, em centavos (HALF_UP), respeitando o teto e nunca passando da base. */
    public BigDecimal calcularDesconto(BigDecimal base) {
        if (base == null || base.signum() <= 0) {
            return BigDecimal.ZERO.setScale(2);
        }
        BigDecimal desconto = tipoDesconto == TipoDescontoEnum.PERCENTUAL
                ? base.multiply(valor).divide(CEM, 2, RoundingMode.HALF_UP)
                : valor;
        if (valorMaximoDesconto != null) {
            desconto = desconto.min(valorMaximoDesconto);
        }
        return desconto.min(base).setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * Confere a validade e as condições e calcula o desconto. Recusa com {@link #NAO_SE_APLICA} quando nenhum
     * grupo vale, nenhum item é elegível ou não há frete a descontar.
     */
    public AplicacaoCupom aplicar(ContextoCupom contexto, Instant agora) {
        exigirValidoEm(agora);
        TreeSet<Integer> elegiveis = itensElegiveis(contexto);
        if (elegiveis.isEmpty()) {
            throw new RegraDeNegocioException(NAO_SE_APLICA);
        }
        List<BigDecimal> semDesconto = contexto.itens().stream().map(item -> BigDecimal.ZERO.setScale(2)).toList();
        if (alvo == AlvoDescontoEnum.FRETE) {
            BigDecimal descontoFrete = calcularDesconto(contexto.valorFrete());
            if (descontoFrete.signum() == 0) {
                throw new RegraDeNegocioException(NAO_SE_APLICA);
            }
            return new AplicacaoCupom(semDesconto, descontoFrete);
        }
        return new AplicacaoCupom(ratear(contexto, elegiveis), BigDecimal.ZERO.setScale(2));
    }

    private TreeSet<Integer> itensElegiveis(ContextoCupom contexto) {
        TreeSet<Integer> elegiveis = new TreeSet<>();
        if (grupos.isEmpty()) {
            IntStream.range(0, contexto.itens().size()).forEach(elegiveis::add);
            return elegiveis;
        }
        grupos.forEach(grupo -> elegiveis.addAll(grupo.itensElegiveis(contexto)));
        return elegiveis;
    }

    /**
     * Desconto proporcional ao total de cada item elegível, arredondado para baixo; a sobra de centavos vai para
     * o último elegível, para a soma fechar exatamente no desconto.
     */
    private List<BigDecimal> ratear(ContextoCupom contexto, TreeSet<Integer> elegiveis) {
        BigDecimal base = elegiveis.stream().map(i -> ContextoCupom.totalDoItem(contexto.itens().get(i)))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal desconto = calcularDesconto(base);
        List<BigDecimal> porItem = new ArrayList<>(contexto.itens().stream()
                .map(item -> BigDecimal.ZERO.setScale(2)).toList());
        BigDecimal distribuido = BigDecimal.ZERO;
        int ultimo = elegiveis.last();
        for (int i : elegiveis) {
            if (i == ultimo) {
                porItem.set(i, desconto.subtract(distribuido));
            } else {
                BigDecimal parte = desconto.multiply(ContextoCupom.totalDoItem(contexto.itens().get(i)))
                        .divide(base, 2, RoundingMode.DOWN);
                porItem.set(i, parte);
                distribuido = distribuido.add(parte);
            }
        }
        return porItem;
    }

    public void desativar() {
        ativo = false;
    }

    public void reativar() {
        ativo = true;
    }

    /**
     * Aplica uma edição mantendo id, usos, situação (muda só por {@link #desativar}/{@link #reativar}), autor e data
     * de criação. Cupom já usado só aceita mudar descrição, fim da validade e limites.
     */
    public Cupom editar(Cupom alteracao) {
        if (usos > 0 && mudaDescontoOuCondicoes(alteracao)) {
            throw new RegraDeNegocioException("O cupom já foi usado: só é possível alterar a descrição, o fim da "
                    + "validade, os limites de uso e a situação. Para mudar o desconto ou as condições, crie outro cupom.");
        }
        return alteracao.toBuilder().id(id).usos(usos).ativo(ativo).funcionarioId(funcionarioId).criadoEm(criadoEm)
                .build();
    }

    private boolean mudaDescontoOuCondicoes(Cupom outro) {
        return !Objects.equals(codigo, outro.codigo)
                || alvo != outro.alvo
                || tipoDesconto != outro.tipoDesconto
                || !mesmoValor(valor, outro.valor)
                || !mesmoValor(valorMaximoDesconto, outro.valorMaximoDesconto)
                || !Objects.equals(validoDe, outro.validoDe)
                || !condicoes().equals(outro.condicoes());
    }

    private static boolean mesmoValor(BigDecimal a, BigDecimal b) {
        return a == null ? b == null : b != null && a.compareTo(b) == 0;
    }

    /** As condições sem os ids: ordem do grupo e campo, operador e valor de cada regra. */
    private List<String> condicoes() {
        return grupos.stream().map(grupo -> grupo.getOrdem() + ":" + grupo.getRegras().stream()
                .map(regra -> regra.getCampo() + " " + regra.getOperador() + " " + regra.getValor()).toList()).toList();
    }

    @Override
    public String toString() {
        return "Cupom[id=" + id + ", codigo=" + codigo + ", alvo=" + alvo + ", tipo=" + tipoDesconto
                + ", ativo=" + ativo + ", grupos=" + grupos.size() + "]";
    }
}
