package br.com.fiap.rei_dos_piratas.domain.entity.cupom;

import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import static br.com.fiap.rei_dos_piratas.domain.entity.cupom.TipoDadoRegraCupom.*;

/**
 * Operadores (expressões) das regras de cupom. Cada um tem uma linha em OPERADORES_REGRA_CUPOM com o mesmo código.
 */
public enum OperadorRegraCupom {
    IGUAL(EnumSet.allOf(TipoDadoRegraCupom.class), Aridade.UM),
    DIFERENTE(EnumSet.allOf(TipoDadoRegraCupom.class), Aridade.UM),
    MAIOR(EnumSet.of(NUMERO, DATA), Aridade.UM),
    MAIOR_OU_IGUAL(EnumSet.of(NUMERO, DATA), Aridade.UM),
    MENOR(EnumSet.of(NUMERO, DATA), Aridade.UM),
    MENOR_OU_IGUAL(EnumSet.of(NUMERO, DATA), Aridade.UM),
    CONTEM(EnumSet.of(TEXTO), Aridade.UM),
    EM_LISTA(EnumSet.of(TEXTO, NUMERO, DATA, ENUM, GENERO), Aridade.LISTA),
    FORA_DA_LISTA(EnumSet.of(TEXTO, NUMERO, DATA, ENUM, GENERO), Aridade.LISTA),
    ENTRE(EnumSet.of(NUMERO, DATA), Aridade.DOIS);

    /** Quantos valores a regra leva: um, uma lista (separada por ';') ou dois (mínimo;máximo). */
    public enum Aridade { UM, LISTA, DOIS }

    public static final String SEPARADOR = ";";

    private final Set<TipoDadoRegraCupom> tipos;
    private final Aridade aridade;

    OperadorRegraCupom(Set<TipoDadoRegraCupom> tipos, Aridade aridade) {
        this.tipos = tipos;
        this.aridade = aridade;
    }

    public boolean aceita(TipoDadoRegraCupom tipo) {
        return tipos.contains(tipo);
    }

    public Aridade aridade() {
        return aridade;
    }

    /** Aplica o operador. Campo sem valor nunca satisfaz a regra. */
    public boolean aplicar(TipoDadoRegraCupom tipo, Object esquerdo, List<Object> direita) {
        if (esquerdo == null || direita.isEmpty() || direita.stream().anyMatch(Objects::isNull)) {
            return false;
        }
        Object primeiro = direita.get(0);
        return switch (this) {
            case IGUAL -> tipo.iguais(esquerdo, primeiro);
            case DIFERENTE -> !tipo.iguais(esquerdo, primeiro);
            case MAIOR -> tipo.comparar(esquerdo, primeiro) > 0;
            case MAIOR_OU_IGUAL -> tipo.comparar(esquerdo, primeiro) >= 0;
            case MENOR -> tipo.comparar(esquerdo, primeiro) < 0;
            case MENOR_OU_IGUAL -> tipo.comparar(esquerdo, primeiro) <= 0;
            case CONTEM -> tipo.contem(esquerdo, primeiro);
            case EM_LISTA -> direita.stream().anyMatch(valor -> tipo.iguais(esquerdo, valor));
            case FORA_DA_LISTA -> direita.stream().noneMatch(valor -> tipo.iguais(esquerdo, valor));
            case ENTRE -> tipo.comparar(esquerdo, primeiro) >= 0 && tipo.comparar(esquerdo, direita.get(1)) <= 0;
        };
    }
}
