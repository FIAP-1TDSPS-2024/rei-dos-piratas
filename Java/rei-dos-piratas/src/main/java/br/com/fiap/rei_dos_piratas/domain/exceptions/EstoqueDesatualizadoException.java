package br.com.fiap.rei_dos_piratas.domain.exceptions;

import lombok.Getter;

/** O estoque mudou desde que a pessoa viu o valor na tela: nada foi gravado. */
@Getter
public class EstoqueDesatualizadoException extends RuntimeException {
    private final int estoqueAtual;

    public EstoqueDesatualizadoException(int estoqueAtual) {
        super("O estoque mudou enquanto você editava. Agora são " + estoqueAtual + " unidades. Confira e tente de novo.");
        this.estoqueAtual = estoqueAtual;
    }
}
