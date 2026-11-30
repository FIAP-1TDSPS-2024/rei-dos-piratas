package br.com.fiap.rei_dos_piratas.domain.gateway;

/** Destinatário da nota. {@code codigoMunicipio}: código IBGE de 7 dígitos. Tem CPF e endereço: não aparece no toString. */
public record DestinatarioNotaFiscal(
        String documento,
        String nome,
        String logradouro,
        String numero,
        String complemento,
        String bairro,
        String codigoMunicipio,
        String municipio,
        String uf,
        String cep
) {
    @Override
    public String toString() {
        return "DestinatarioNotaFiscal[dados pessoais omitidos]";
    }
}
