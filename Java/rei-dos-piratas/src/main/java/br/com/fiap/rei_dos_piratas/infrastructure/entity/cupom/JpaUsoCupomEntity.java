package br.com.fiap.rei_dos_piratas.infrastructure.entity.cupom;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

/** Uso de cupom. Cupom, pedido e cliente são outros agregados: só os ids. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "USOS_CUPOM")
public class JpaUsoCupomEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "cupom_id", nullable = false, updatable = false)
    private Long cupomId;

    @Column(name = "pedido_id", nullable = false, updatable = false, unique = true)
    private Long pedidoId;

    @Column(name = "cliente_id", nullable = false, updatable = false)
    private Long clienteId;

    @Column(name = "valor_desconto", nullable = false, precision = 10, scale = 2, updatable = false)
    private BigDecimal valorDesconto;

    @Column(name = "usado_em", nullable = false, updatable = false)
    private Instant usadoEm;

    @Column(name = "liberado_em")
    private Instant liberadoEm;

    @Override
    public String toString() {
        return "JpaUsoCupomEntity[id=" + id + ", cupomId=" + cupomId + ", pedidoId=" + pedidoId + "]";
    }
}
