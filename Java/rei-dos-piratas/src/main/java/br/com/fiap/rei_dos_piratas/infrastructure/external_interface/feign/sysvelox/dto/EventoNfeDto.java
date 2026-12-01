package br.com.fiap.rei_dos_piratas.infrastructure.external_interface.feign.sysvelox.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Corpo do webhook de NF-e da SysVelox (skill sysvelox-nfe, referencias/webhooks.md). JSON em snake_case
 * (configuração global do Jackson). Todos os campos são opcionais: a documentação e o OpenAPI divergem (P-10).
 * As datas ({@code authorized_at}, {@code cancelled_at}) e os links do DANFE são ignorados: o formato das datas
 * não está documentado e um formato errado faria a mensagem inteira falhar na leitura.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record EventoNfeDto(
        String event,
        String documentId,
        String companyId,
        Integer number,
        Integer series,
        String accessKey,
        String protocol,
        String rejectCode,
        String rejectReason
) {}
