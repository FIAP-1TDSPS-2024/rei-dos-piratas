package br.com.fiap.rei_dos_piratas.infrastructure.external_interface.feign.sysvelox.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;

/**
 * Payload de POST /v1/nfe. Valores em centavos. Campos nulos não são enviados.
 * Sem {@code transportadora} por enquanto: é opcional na API.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record NfeRequestDto(
    String companyId,
    List<NfeRequestItemDto> items,
    NfeRequestDestinatarioDto destinatario,
    SysVeloxNfePaymentEnum paymentMethod,
    Long discountCents,
    Long freightCents,
    Long insuranceCents,
    Long otherExpensesCents,
    Integer modalidadeFrete,
    NfeRequestVolumesDto volumes,
    String informacoesComplementares,
    Integer indFinal,
    Integer indPres,

    // Campos de devolução (finalidade 4)
    String documentoReferenciado,
    Integer finalidade,
    String natOp
) {}
