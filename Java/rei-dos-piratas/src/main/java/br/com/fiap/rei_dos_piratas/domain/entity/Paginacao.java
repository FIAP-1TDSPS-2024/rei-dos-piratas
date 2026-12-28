package br.com.fiap.rei_dos_piratas.domain.entity;

import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;

/** Página pedida (a primeira é 0). Tamanho acima do máximo é reduzido ao máximo, sem erro. */
public record Paginacao(int pagina, int tamanho) {

    public static final int TAMANHO_MAXIMO = 100;

    public Paginacao {
        if (pagina < 0) {
            throw new RegraDeNegocioException("O número da página não pode ser negativo.");
        }
        if (tamanho < 1) {
            throw new RegraDeNegocioException("O tamanho da página deve ser maior que zero.");
        }
        tamanho = Math.min(tamanho, TAMANHO_MAXIMO);
    }
}
