package br.com.fiap.rei_dos_piratas.domain.entity.fiscal;

/** Código Especificador da Substituição Tributária (7 dígitos). O id é o próprio código. */
public record Cest(Long id, String nome, String descricao) {

    /** Código como vai na nota, com zeros à esquerda. */
    public String codigo() {
        return String.format("%07d", id);
    }
}
