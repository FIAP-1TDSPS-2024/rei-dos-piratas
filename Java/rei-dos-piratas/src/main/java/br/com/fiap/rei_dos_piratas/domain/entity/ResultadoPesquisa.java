package br.com.fiap.rei_dos_piratas.domain.entity;

import java.util.function.Function;

/**
 * Página de uma pesquisa.
 *
 * @param aproximada nada tinha o texto pedido: os itens são os de grafia parecida (erro de digitação)
 */
public record ResultadoPesquisa<T>(Page<T> pagina, boolean aproximada) {

    public static <T> ResultadoPesquisa<T> de(Page<T> pagina) {
        return new ResultadoPesquisa<>(pagina, false);
    }

    public <R> ResultadoPesquisa<R> map(Function<? super T, ? extends R> conversao) {
        return new ResultadoPesquisa<>(pagina.map(conversao), aproximada);
    }
}
