package br.com.fiap.rei_dos_piratas.domain.gateway;

import java.math.BigDecimal;

/**
 * Item da nota, com os códigos já formatados (ex.: {@code InformacaoFiscal.ncm.codigo()}).
 * {@code cest} é opcional. Preço em reais, com no máximo 2 casas.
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
        BigDecimal precoUnitario
) {}
