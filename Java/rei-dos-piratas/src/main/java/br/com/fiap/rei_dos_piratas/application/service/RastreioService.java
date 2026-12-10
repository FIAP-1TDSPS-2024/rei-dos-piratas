package br.com.fiap.rei_dos_piratas.application.service;

import br.com.fiap.rei_dos_piratas.domain.entity.EventoRastreio;

/**
 * Atualiza o pedido ou a devolução dona do envio a partir de um evento de rastreio já validado e traduzido,
 * com idempotência pelo {@code EventoExterno}.
 */
public interface RastreioService {
    /** @param payload corpo bruto do fornecedor, guardado no {@code EventoExterno} */
    void processarEvento(EventoRastreio evento, String payload);
}
