package br.com.fiap.rei_dos_piratas.domain.entity.fiscal;

/** Origem da mercadoria (0 a 8). O id é o próprio código. */
public record OrigemMercadoria(Long id, String nome, String descricao) {

    /** Código como vai na nota, com zeros à esquerda. */
    public String codigo() {
        return String.format("%01d", id);
    }
}
