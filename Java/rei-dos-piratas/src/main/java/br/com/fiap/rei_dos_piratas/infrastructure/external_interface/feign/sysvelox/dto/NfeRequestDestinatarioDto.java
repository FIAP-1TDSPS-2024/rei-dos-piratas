package br.com.fiap.rei_dos_piratas.infrastructure.external_interface.feign.sysvelox.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

/** Destinatário da nota. Tem CPF, nome e endereço do cliente: nunca logar este objeto. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record NfeRequestDestinatarioDto(
    String documento,
    String nome,
    NfeRequestDestinatarioEnderecoDto endereco
) {
    @Override
    public String toString() {
        return "NfeRequestDestinatarioDto[dados pessoais omitidos]";
    }
}
