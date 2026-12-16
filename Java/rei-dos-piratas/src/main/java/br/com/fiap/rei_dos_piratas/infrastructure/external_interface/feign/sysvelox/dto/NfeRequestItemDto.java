package br.com.fiap.rei_dos_piratas.infrastructure.external_interface.feign.sysvelox.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Item da nota. {@code ncm} é texto de 8 dígitos (zeros à esquerda contam) e
 * {@code origemMercadoria} é número de 0 a 8, como no OpenAPI da SysVelox.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record NfeRequestItemDto(
    String description,
    String ncm,
    String cfop,
    String unit,
    String csosn,
    String cstPis,
    String cstCofins,
    Integer origemMercadoria,
    String cest,
    Integer quantity,
    Long unitPriceCents,
    Long discountCents
) {}
