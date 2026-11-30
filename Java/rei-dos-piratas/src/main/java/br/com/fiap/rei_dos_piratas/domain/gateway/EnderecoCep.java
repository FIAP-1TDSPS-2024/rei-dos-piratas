package br.com.fiap.rei_dos_piratas.domain.gateway;

/**
 * Endereço oficial de um CEP. Logradouro e bairro vêm vazios no CEP geral (cidade inteira),
 * caso em que valem os informados pelo cliente.
 *
 * @param codigoMunicipio código IBGE do município (7 dígitos), exigido na NF-e; nulo se o fornecedor não informar
 */
public record EnderecoCep(String cep, String logradouro, String bairro, String cidade,
                          String estadoNome, String estadoSigla, String codigoMunicipio) {

    public EnderecoCep(String cep, String logradouro, String bairro, String cidade,
                       String estadoNome, String estadoSigla) {
        this(cep, logradouro, bairro, cidade, estadoNome, estadoSigla, null);
    }

    /** CEP geral: o fornecedor não informa rua nem bairro. */
    public boolean geral() {
        return logradouro == null || logradouro.isBlank();
    }
}
