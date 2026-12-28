package br.com.fiap.rei_dos_piratas.domain.entity;

import java.util.function.Function;
import java.util.List;

/** @param totalItems itens em todas as páginas; nulo = não contado */
public record Page<T>(int numberOfPages,
                      int pageNumber,
                      List<T> pageItems,
                      Long totalItems)
{
    public Page(int numberOfPages, int pageNumber, List<T> pageItems) {
        this(numberOfPages, pageNumber, pageItems, null);
    }

    /** A mesma página com os itens convertidos. */
    public <R> Page<R> map(Function<? super T, ? extends R> conversao) {
        return new Page<>(numberOfPages, pageNumber, pageItems.stream().<R>map(conversao).toList(), totalItems);
    }
}
