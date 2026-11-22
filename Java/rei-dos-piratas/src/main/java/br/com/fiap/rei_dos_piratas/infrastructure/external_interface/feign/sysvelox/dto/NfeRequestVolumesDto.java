package br.com.fiap.rei_dos_piratas.infrastructure.external_interface.feign.sysvelox.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;

/** Volumes transportados (opcional). Subcampos da referência da SysVelox, §9. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record NfeRequestVolumesDto(
    Integer quantidade,
    String especie,
    BigDecimal pesoLiquidoKg,
    BigDecimal pesoBrutoKg
) {}
