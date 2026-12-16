package br.com.fiap.rei_dos_piratas.domain.gateway;

import java.math.BigDecimal;

/**
 * Item da nota, com os códigos já formatados (ex.: {@code InformacaoFiscal.ncm.codigo()}).
 * {@code cest} é opcional. Preço em reais, com no máximo 2 casas. {@code desconto} é o desconto total do item
 * (não por unidade), zero quando não há.
 */
public record ItemNotaFiscal(
        String descricao,
        String ncm,
        String cfop,
        String unidade,
        String csosn,
        String cstPis,
        String cstCofins,
        Integer origem,
        String cest,
        int quantidade,
        BigDecimal precoUnitario,
        BigDecimal desconto
) {

    public ItemNotaFiscal {
        desconto = desconto == null ? BigDecimal.ZERO : desconto;
    }

    /** Item sem desconto. */
    public ItemNotaFiscal(String descricao, String ncm, String cfop, String unidade, String csosn, String cstPis,
                          String cstCofins, Integer origem, String cest, int quantidade, BigDecimal precoUnitario) {
        this(descricao, ncm, cfop, unidade, csosn, cstPis, cstCofins, origem, cest, quantidade, precoUnitario,
                BigDecimal.ZERO);
    }
}
