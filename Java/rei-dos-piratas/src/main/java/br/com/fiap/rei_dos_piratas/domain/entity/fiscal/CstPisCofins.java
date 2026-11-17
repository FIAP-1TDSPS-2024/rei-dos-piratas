package br.com.fiap.rei_dos_piratas.domain.entity.fiscal;

/** CST de PIS/COFINS (2 dígitos). O id é o próprio código. */
public record CstPisCofins(Long id, String nome, String descricao) {

    /** Código como vai na nota, com zeros à esquerda. */
    public String codigo() {
        return String.format("%02d", id);
    }
}
