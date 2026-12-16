package br.com.fiap.rei_dos_piratas.domain.entity.cupom;

import lombok.Getter;

import java.math.BigDecimal;
import java.time.Instant;

/** Uso de um cupom num pedido. Liberado quando o pedido é cancelado (o uso volta ao cupom). */
@Getter
public class UsoCupom {
    private final Long id;
    private final Long cupomId;
    private final Long pedidoId;
    private final Long clienteId;
    private final BigDecimal valorDesconto;
    private final Instant usadoEm;
    private Instant liberadoEm;

    public UsoCupom(Long id, Long cupomId, Long pedidoId, Long clienteId, BigDecimal valorDesconto,
                    Instant usadoEm, Instant liberadoEm) {
        this.id = id;
        this.cupomId = cupomId;
        this.pedidoId = pedidoId;
        this.clienteId = clienteId;
        this.valorDesconto = valorDesconto;
        this.usadoEm = usadoEm;
        this.liberadoEm = liberadoEm;
    }

    public static UsoCupom registrar(Long cupomId, Long pedidoId, Long clienteId, BigDecimal valorDesconto,
                                     Instant agora) {
        return new UsoCupom(null, cupomId, pedidoId, clienteId, valorDesconto, agora, null);
    }

    public boolean ativo() {
        return liberadoEm == null;
    }

    /** Libera o uso uma vez só. Devolve se liberou agora. */
    public boolean liberar(Instant agora) {
        if (liberadoEm != null) {
            return false;
        }
        liberadoEm = agora;
        return true;
    }
}
