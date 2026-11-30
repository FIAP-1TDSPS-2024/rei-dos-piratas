package br.com.fiap.rei_dos_piratas.domain.gateway;

import br.com.fiap.rei_dos_piratas.domain.Enum.StatusNotaFiscalEnum;

/** Resultado do cancelamento (síncrono). A data do cancelamento é registrada pelo serviço. */
public record NotaFiscalCancelada(String idDocumento, StatusNotaFiscalEnum status) {}
