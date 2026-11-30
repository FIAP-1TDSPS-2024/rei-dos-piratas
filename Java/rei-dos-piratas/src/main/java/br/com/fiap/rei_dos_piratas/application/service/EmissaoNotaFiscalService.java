package br.com.fiap.rei_dos_piratas.application.service;

/** Emissão das notas fiscais no emissor (SysVelox), fora da transação de quem pede. */
public interface EmissaoNotaFiscalService {

    /**
     * Envia ao emissor a nota de venda do pedido que ainda aguarda emissão; sem nota pendente, não faz nada.
     * Repetir é seguro: a chave de idempotência é a da nota.
     */
    void emitirNotaDeVenda(Long pedidoId);
}
