package br.com.fiap.rei_dos_piratas.infrastructure.entity.negocio;

import br.com.fiap.rei_dos_piratas.domain.Enum.StatusEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.TipoPagamentoEnum;
import br.com.fiap.rei_dos_piratas.infrastructure.entity.endereco.JpaEnderecoEntity;
import br.com.fiap.rei_dos_piratas.infrastructure.entity.usuarios.JpaClienteEntity;
import br.com.fiap.rei_dos_piratas.infrastructure.mapper.jpa.endereco.JpaEnderecoMapper;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Entity
@Table(name = "PEDIDOS")
public class JpaPedidoEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private LocalDate dataPedido;

    private LocalDate dataEntrega;

    private LocalDate dataPrevisaoEntrega;

    private LocalDate dataCancelamento;

    @Column(nullable = false)
    private BigDecimal valorTotal;

    @Column(nullable = false)
    private BigDecimal valorFrete;

    @Column(nullable = false, length = 50)
    @Enumerated(EnumType.STRING)
    private StatusEnum status;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cliente_id", nullable = false)
    private JpaClienteEntity cliente;

    @OneToMany(mappedBy = "pedido", cascade = CascadeType.ALL, fetch = FetchType.EAGER, orphanRemoval = true)
    private List<JpaProdutosPedidoEntity> produtosAdicionados;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "endereco_entrega_id", nullable = false)
    private JpaEnderecoEntity enderecoEntrega;

    private Long servicoEntrega;

    @OneToOne(mappedBy = "pedido", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private br.com.fiap.rei_dos_piratas.infrastructure.entity.fiscal.JpaNotaFiscalEntity notaFiscal;

    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(length = 36)
    private UUID pedidoFrete;

    private String protocoloEnvio;

    private String statusEnvio;

    private String tracking;

    @Column(length = 500)
    private String trackingUrl;

    @OneToOne(mappedBy = "pedido", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private JpaPagamentoEntity pagamento;

    /** Cupom usado (outro agregado: só o id). */
    @Column(name = "cupom_id")
    private Long cupomId;

    /** Código do cupom, só para leitura. */
    @org.hibernate.annotations.Formula("(SELECT c.codigo FROM CUPONS c WHERE c.id = cupom_id)")
    private String codigoCupom;

    @Column(name = "desconto_itens", nullable = false, precision = 10, scale = 2)
    private BigDecimal descontoItens = BigDecimal.ZERO;

    @Column(name = "desconto_frete", nullable = false, precision = 10, scale = 2)
    private BigDecimal descontoFrete = BigDecimal.ZERO;

    public JpaPedidoEntity(Long id, LocalDate dataPedido, LocalDate dataEntrega, LocalDate dataPrevisaoEntrega,
                           LocalDate dataCancelamento, BigDecimal valorTotal, BigDecimal valorFrete, StatusEnum status,
                           JpaClienteEntity cliente, List<JpaProdutosPedidoEntity> produtosAdicionados,
                           JpaEnderecoEntity enderecoEntrega, Long servicoEntrega,
                           br.com.fiap.rei_dos_piratas.infrastructure.entity.fiscal.JpaNotaFiscalEntity notaFiscal,
                           UUID pedidoFrete, String protocoloEnvio, String statusEnvio, String tracking,
                           String trackingUrl, JpaPagamentoEntity pagamento) {
        this(id, dataPedido, dataEntrega, dataPrevisaoEntrega, dataCancelamento, valorTotal, valorFrete, status,
                cliente, produtosAdicionados, enderecoEntrega, servicoEntrega, notaFiscal, pedidoFrete, protocoloEnvio,
                statusEnvio, tracking, trackingUrl, pagamento, null, null, BigDecimal.ZERO, BigDecimal.ZERO);
    }
}
