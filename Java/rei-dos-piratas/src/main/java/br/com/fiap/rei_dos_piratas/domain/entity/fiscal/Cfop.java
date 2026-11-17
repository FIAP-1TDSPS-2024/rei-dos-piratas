package br.com.fiap.rei_dos_piratas.domain.entity.fiscal;

/** Código Fiscal de Operações e Prestações (4 dígitos). O id é o próprio código. */
public record Cfop(Long id, String nome, String descricao) {

    /** Código como vai na nota, com zeros à esquerda. */
    public String codigo() {
        return String.format("%04d", id);
    }
}
