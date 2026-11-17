package br.com.fiap.rei_dos_piratas.domain.entity.fiscal;

/** Nomenclatura Comum do Mercosul (8 dígitos). O id é o próprio código. */
public record Ncm(Long id, String nome, String descricao) {

    /** Código como vai na nota, com zeros à esquerda. */
    public String codigo() {
        return String.format("%08d", id);
    }
}
