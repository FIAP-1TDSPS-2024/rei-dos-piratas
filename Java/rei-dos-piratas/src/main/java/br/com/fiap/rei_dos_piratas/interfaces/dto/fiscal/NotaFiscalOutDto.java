package br.com.fiap.rei_dos_piratas.interfaces.dto.fiscal;

import br.com.fiap.rei_dos_piratas.domain.Enum.StatusNotaFiscalEnum;

/** Situação da nota fiscal de venda do pedido, para o painel do funcionário. */
public record NotaFiscalOutDto(
        StatusNotaFiscalEnum status,
        Integer numero,
        Integer serie,
        String chaveAcesso,
        String codigoRejeicao,
        String motivoRejeicao,
        boolean xmlGuardado
) {}
