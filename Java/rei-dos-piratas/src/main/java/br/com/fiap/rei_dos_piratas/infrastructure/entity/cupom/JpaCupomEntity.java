package br.com.fiap.rei_dos_piratas.infrastructure.entity.cupom;

import br.com.fiap.rei_dos_piratas.domain.Enum.AlvoDescontoEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.TipoDescontoEnum;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "CUPONS")
public class JpaCupomEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 40, unique = true)
    private String codigo;

    @Column(length = 200)
    private String descricao;

    @Enumerated(EnumType.STRING)
    @Column(name = "alvo_desconto", nullable = false, length = 20)
    private AlvoDescontoEnum alvo;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_desconto", nullable = false, length = 20)
    private TipoDescontoEnum tipoDesconto;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal valor;

    @Column(name = "valor_maximo_desconto", precision = 10, scale = 2)
    private BigDecimal valorMaximoDesconto;

    @Column(name = "valido_de", nullable = false)
    private Instant validoDe;

    @Column(name = "valido_ate", nullable = false)
    private Instant validoAte;

    @Column(name = "limite_usos")
    private Integer limiteUsos;

    /** Só gravado na criação; depois muda apenas pelo UPDATE atômico do repositório. */
    @Column(nullable = false, updatable = false)
    private int usos;

    @Column(name = "limite_usos_por_cliente")
    private Integer limiteUsosPorCliente;

    @Column(nullable = false)
    private boolean ativo;

    @Column(name = "funcionario_id", nullable = false, updatable = false)
    private Long funcionarioId;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    @OneToMany(mappedBy = "cupom", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("ordem")
    private List<JpaGrupoRegraCupomEntity> grupos = new ArrayList<>();

    @Override
    public String toString() {
        return "JpaCupomEntity[id=" + id + ", codigo=" + codigo + "]";
    }
}
