package br.com.fiap.rei_dos_piratas.infrastructure.external_interface.feign.asaas.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/** Resposta de {@code GET /v3/payments} (listagem paginada); só os campos que usamos. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ListaCobrancasResponseDto(
        @JsonProperty("hasMore") Boolean hasMore,
        @JsonProperty("data") List<Item> data
) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Item(
            @JsonProperty("id") String id,
            @JsonProperty("status") String status,
            @JsonProperty("externalReference") String externalReference,
            @JsonProperty("deleted") Boolean deleted
    ) {}
}
