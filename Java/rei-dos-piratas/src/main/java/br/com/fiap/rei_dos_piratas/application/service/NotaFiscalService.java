package br.com.fiap.rei_dos_piratas.application.service;

import br.com.fiap.rei_dos_piratas.domain.entity.fiscal.EventoNfe;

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

    /**
     * Aplica um evento do emissor (webhook) à nota do pedido ou da devolução com o mesmo id de documento, com a
     * mesma regra da consulta (status só avança, XML guardado, nota de pedido cancelado é cancelada).
     *
     * @return {@code false} se o documento não é de nenhuma nota nossa (evento descartado)
     */
    boolean processarEvento(EventoNfe evento);

    /** Nova tentativa de cancelar a nota de um pedido já cancelado (o cancelamento automático falhou). */
    void cancelarNotaDePedidoCancelado(Long pedidoId);
}
