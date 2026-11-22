package br.com.fiap.rei_dos_piratas.infrastructure.external_interface.feign.sysvelox.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

/** Endereço do destinatário. {@code codigoMunicipio} é o código IBGE de 7 dígitos (não o nome da cidade). */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record NfeRequestDestinatarioEnderecoDto(
    String logradouro,
    String numero,
    String complemento,
    String bairro,
    String codigoMunicipio,
    String municipioNome,
    String uf,
    String cep
) {}
