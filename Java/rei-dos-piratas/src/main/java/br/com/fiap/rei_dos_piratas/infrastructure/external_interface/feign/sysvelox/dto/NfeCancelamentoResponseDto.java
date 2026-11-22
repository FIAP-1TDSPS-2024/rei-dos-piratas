package br.com.fiap.rei_dos_piratas.infrastructure.external_interface.feign.sysvelox.dto;

/** Resposta 200 do cancelamento (síncrono). */
public record NfeCancelamentoResponseDto(
    String id,
    SysveloxNfeStatusEnum status,
    String canceladoEm
) {}
