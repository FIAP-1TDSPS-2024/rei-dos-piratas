package br.com.fiap.rei_dos_piratas.domain.gateway;

import br.com.fiap.rei_dos_piratas.domain.Enum.StatusNotaFiscalEnum;

/** Aceite da emissão: o resultado (autorização ou rejeição) chega depois. */
public record NotaFiscalAceita(String idDocumento, StatusNotaFiscalEnum status) {}
