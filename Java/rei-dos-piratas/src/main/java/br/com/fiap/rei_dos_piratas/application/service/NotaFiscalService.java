package br.com.fiap.rei_dos_piratas.application.service;

/** Acompanhamento das notas já enviadas ao emissor: situação, guarda do XML, cancelamento e DANFE. */
public interface NotaFiscalService {

    /**
     * Consulta a nota de venda do pedido no emissor e aplica a situação. Autorizada, guarda o XML no nosso
     * armazenamento (uma vez). Nota que ainda não chegou ao emissor não é consultada.
     */
    void atualizarSituacao(Long pedidoId);

    /** Cancela no emissor a nota de venda autorizada do pedido. */
    void cancelarNotaDeVenda(Long pedidoId, String justificativa);

    /** PDF do DANFE (A4) da nota de venda, buscado no emissor. */
    byte[] baixarDanfe(Long pedidoId);

    /** Pedidos cancelados com a nota de venda ainda autorizada: precisam de nova tentativa ou ação manual. */
    java.util.List<br.com.fiap.rei_dos_piratas.domain.entity.Pedido> listarPedidosComNotaACancelar();

    /** Nova tentativa de cancelar a nota de um pedido já cancelado (o cancelamento automático falhou). */
    void cancelarNotaDePedidoCancelado(Long pedidoId);
}
