package br.com.fiap.rei_dos_piratas.application.service;

import br.com.fiap.rei_dos_piratas.domain.entity.Pedido;

/** Uso de cupom no pedido: aplicação do desconto, reserva do uso e liberação no cancelamento. */
public interface CupomPedidoService {

    /**
     * Aplica o cupom informado em {@link Pedido#getCodigoCupom()} (frete já consultado, antes do total). Sem código,
     * o pedido fica sem desconto. Cupom inexistente, fora da validade, esgotado ou que não se aplica: erro de negócio.
     */
    void aplicar(Pedido pedido);

    /**
     * Depois de gravar o pedido, na mesma transação: reserva um uso do cupom (atômico), confere o limite por cliente
     * e registra o uso. Pedido sem cupom: nada a fazer. Erro de negócio desfaz a transação inteira.
     */
    void registrarUso(Pedido pedidoCriado);

    /** Cancelamento: devolve o uso ao cupom uma vez só (repetir não tem efeito). Exige transação. */
    void liberarUso(Long pedidoId);
}
