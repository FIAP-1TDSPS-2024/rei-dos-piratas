package br.com.fiap.rei_dos_piratas.infrastructure.external_interface.feign.sysvelox.dto;

/** Resposta de GET /v1/notas/{id}. */
public record NfeDocumentoResponseDto(
    String id,
    String tipo,
    SysveloxNfeStatusEnum status,
    Integer numero,
    Integer serie,
    String chaveAcesso,
    String protocolo,
    Boolean simulado,
    String danfeUrl,
    NfeRejeicaoDto rejeicao
) {}
