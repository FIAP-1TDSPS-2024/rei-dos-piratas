package br.com.fiap.rei_dos_piratas.infrastructure.entity.negocio;

import br.com.fiap.rei_dos_piratas.domain.Enum.OrigemMovimentacaoEstoqueEnum;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;

import java.time.Instant;

/** Linha do histórico do estoque. Produto, funcionário, pedido e devolução são outros agregados: só os ids. */
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Immutable
@Entity
@Table(name = "MOVIMENTACOES_ESTOQUE")
public class JpaMovimentacaoEstoqueEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "produto_id", nullable = false)
    private Long produtoId;

    @Column(nullable = false)
    private int quantidade;

    @Column(name = "estoque_resultante", nullable = false)
    private int estoqueResultante;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private OrigemMovimentacaoEstoqueEnum origem;

    @Column(name = "funcionario_id")
    private Long funcionarioId;

    @Column(name = "pedido_id")
    private Long pedidoId;

    @Column(name = "devolucao_id")
    private Long devolucaoId;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm;
}
