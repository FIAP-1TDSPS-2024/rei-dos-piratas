package br.com.fiap.rei_dos_piratas.infrastructure.external_interface.feign.sysvelox.dto;

/** Resposta 202 da emissão: o resultado chega depois (webhook ou consulta). */
public record NfeResponseDto(
    String id,
    String tipo,
    SysveloxNfeStatusEnum status
) {}
