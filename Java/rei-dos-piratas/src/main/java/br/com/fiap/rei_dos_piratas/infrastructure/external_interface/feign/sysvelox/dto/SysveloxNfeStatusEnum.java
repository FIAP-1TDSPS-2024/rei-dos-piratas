package br.com.fiap.rei_dos_piratas.infrastructure.external_interface.feign.sysvelox.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/** Status do documento na SysVelox (schema {@code Documento.status} do OpenAPI 1.0.0). */
public enum SysveloxNfeStatusEnum {
    /** Na fila ou sendo transmitido. A API usa as duas grafias. */
    @JsonProperty("processando") PROCESSANDO,
    @JsonProperty("processing") PROCESSING,
    /** Autorizado: tem número, série, chave e protocolo. */
    @JsonProperty("authorized") AUTHORIZED,
    /** SEFAZ fora: emitido em EPEC, vira authorized sozinho. */
    @JsonProperty("contingencia") CONTINGENCIA,
    /** Rejeição definitiva: corrigir e emitir de novo. */
    @JsonProperty("rejected") REJECTED,
    /** Falha transitória: continuar consultando. */
    @JsonProperty("error") ERROR,
    @JsonProperty("cancelled") CANCELLED
}
