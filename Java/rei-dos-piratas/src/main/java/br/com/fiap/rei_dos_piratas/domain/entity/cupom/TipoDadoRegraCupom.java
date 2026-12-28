package br.com.fiap.rei_dos_piratas.domain.entity.cupom;

import java.util.Collection;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Locale;

/**
 * Tipo do valor de um campo de regra: define como o texto gravado é lido e como os valores são comparados.
 * Números são {@link BigDecimal} (comparados pelo valor, sem depender da escala), datas são {@link LocalDate}
 * (ISO, {@code 2026-12-16}), texto é comparado sem diferenciar maiúsculas.
 */
public enum TipoDadoRegraCupom {
    TEXTO,
    NUMERO,
    DATA,
    BOOLEANO,
    ENUM,
    /** Códigos dos gêneros do produto (vários por produto); o valor da regra é um código cadastrado. */
    GENERO;

    /** Converte o texto gravado na regra. Devolve {@code null} se o texto não for válido para o tipo. */
    public Object converter(String texto, Class<? extends Enum<?>> tipoEnum) {
        String limpo = texto == null ? "" : texto.trim();
        if (limpo.isEmpty()) {
            return null;
        }
        try {
            return switch (this) {
                case TEXTO -> limpo;
                case NUMERO -> new BigDecimal(limpo);
                case DATA -> LocalDate.parse(limpo);
                case BOOLEANO -> switch (limpo) {
                    case "true" -> Boolean.TRUE;
                    case "false" -> Boolean.FALSE;
                    default -> null;
                };
                case GENERO -> limpo.toUpperCase(Locale.ROOT);
                case ENUM -> constanteDoEnum(tipoEnum, limpo);
            };
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static Object constanteDoEnum(Class<? extends Enum<?>> tipoEnum, String nome) {
        for (Enum<?> constante : tipoEnum.getEnumConstants()) {
            if (constante.name().equals(nome)) {
                return constante;
            }
        }
        return null;
    }

    public boolean iguais(Object a, Object b) {
        return switch (this) {
            case TEXTO -> normalizarTexto(a).equals(normalizarTexto(b));
            case NUMERO, DATA -> comparar(a, b) == 0;
            case BOOLEANO, ENUM -> a.equals(b);
            // O campo traz todos os gêneros do produto: basta um deles
            case GENERO -> ((Collection<?>) a).contains(b);
        };
    }

    /** Só para NUMERO e DATA. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public int comparar(Object a, Object b) {
        return ((Comparable) a).compareTo(b);
    }

    /** Só para TEXTO. */
    public boolean contem(Object texto, Object trecho) {
        return normalizarTexto(texto).contains(normalizarTexto(trecho));
    }

    private static String normalizarTexto(Object valor) {
        return valor.toString().trim().toLowerCase(Locale.ROOT);
    }
}
