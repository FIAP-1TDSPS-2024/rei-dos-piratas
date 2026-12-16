package br.com.fiap.rei_dos_piratas.infrastructure.entity.cupom;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "REGRAS_CUPOM")
public class JpaRegraCupomEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "grupo_id", nullable = false)
    private JpaGrupoRegraCupomEntity grupo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "campo_id", nullable = false)
    private JpaCampoRegraCupomEntity campo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "operador_id", nullable = false)
    private JpaOperadorRegraCupomEntity operador;

    @Column(nullable = false, length = 500)
    private String valor;

    @Override
    public String toString() {
        return "JpaRegraCupomEntity[id=" + id + "]";
    }
}
