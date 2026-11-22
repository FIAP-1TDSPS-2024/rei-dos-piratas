package br.com.fiap.rei_dos_piratas.infrastructure.external_interface.feign.sysvelox.dto;

/**
 * Corpo do cancelamento. A regra dos 15 caracteres é da SEFAZ e pertence ao domínio
 * (a API responde 422 INVALID_JUSTIFICATION se vier menor).
 */
public record NfeCancelamentoRequestDto(String justificativa) {}
