package br.com.fiap.rei_dos_piratas.infrastructure.entity.fiscal;

import br.com.fiap.rei_dos_piratas.domain.Enum.StatusNotaFiscalEnum;
import br.com.fiap.rei_dos_piratas.infrastructure.entity.negocio.JpaDevolucaoEntity;
import br.com.fiap.rei_dos_piratas.infrastructure.entity.negocio.JpaPedidoEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * NF-e. Nota de venda: tem {@code pedido}. Nota de devolução: tem {@code devolucaoEntity} e {@code notaOriginal}
 * (CHECK ck_notas_fiscais_origem na V49).
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "NOTAS_FISCAIS")
public class JpaNotaFiscalEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pedido_id", unique = true)
    private JpaPedidoEntity pedido;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "devolucao_id", unique = true)
    private JpaDevolucaoEntity devolucaoEntity;

    @Column(nullable = false)
    private boolean devolucao;

    // Sem cascade: a nota original é gravada pelo pedido; aqui só vai a FK
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "nota_original_id")
    private JpaNotaFiscalEntity notaOriginal;

    @Column(nullable = false, length = 190, unique = true)
    private String chaveIdempotencia;

    @Column(length = 64, unique = true)
    private String idDocumento;

    @Column(nullable = false, length = 20)
    @Enumerated(EnumType.STRING)
    private StatusNotaFiscalEnum status;

    private Integer numero;

    private Integer serie;

    @Column(length = 44)
    private String chaveAcesso;

    @Column(length = 64)
    private String protocolo;

    @Column(length = 30)
    private String codigoRejeicao;

    @Column(length = 500)
    private String motivoRejeicao;

    @Column(length = 255)
    private String chaveXml;

    @Column(nullable = false)
    private LocalDateTime dataSolicitacao;

    private LocalDateTime dataAutorizacao;

    private LocalDateTime dataCancelamento;
}
