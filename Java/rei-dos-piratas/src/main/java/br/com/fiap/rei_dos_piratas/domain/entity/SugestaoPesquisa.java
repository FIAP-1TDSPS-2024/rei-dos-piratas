package br.com.fiap.rei_dos_piratas.domain.entity;

import br.com.fiap.rei_dos_piratas.domain.Enum.TipoSugestaoEnum;

/** Sugestão durante a digitação: uma série (representa seus volumes) ou um produto. O id é o do {@code tipo}. */
public record SugestaoPesquisa(TipoSugestaoEnum tipo, Long id, String nome) {

    public static SugestaoPesquisa serie(Long id, String nome) {
        return new SugestaoPesquisa(TipoSugestaoEnum.SERIE, id, nome);
    }

    public static SugestaoPesquisa produto(Long id, String nome) {
        return new SugestaoPesquisa(TipoSugestaoEnum.PRODUTO, id, nome);
    }
}
