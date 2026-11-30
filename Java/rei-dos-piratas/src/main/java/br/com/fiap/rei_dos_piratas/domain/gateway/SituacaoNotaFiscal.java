package br.com.fiap.rei_dos_piratas.domain.gateway;

import br.com.fiap.rei_dos_piratas.domain.Enum.StatusNotaFiscalEnum;

/** Situação da nota no emissor: dados da autorização ou da rejeição, conforme o status. */
public record SituacaoNotaFiscal(
        String idDocumento,
        StatusNotaFiscalEnum status,
        Integer numero,
        Integer serie,
        String chaveAcesso,
        String protocolo,
        String codigoRejeicao,
        String motivoRejeicao
) {}
