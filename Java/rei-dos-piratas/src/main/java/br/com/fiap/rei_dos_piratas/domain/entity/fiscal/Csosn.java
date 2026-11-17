package br.com.fiap.rei_dos_piratas.domain.entity.fiscal;

/** Código de Situação da Operação no Simples Nacional (3 dígitos). O id é o próprio código. */
public record Csosn(Long id, String nome, String descricao) {

    /** Código como vai na nota, com zeros à esquerda. */
    public String codigo() {
        return String.format("%03d", id);
    }
}
