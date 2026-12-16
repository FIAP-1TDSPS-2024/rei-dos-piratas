package br.com.fiap.rei_dos_piratas.infrastructure.entity.cupom;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Catálogo dos campos de regra de cupom (somente leitura; só migration altera). */
@Getter
@NoArgsConstructor
@Entity
@Table(name = "CAMPOS_REGRA_CUPOM")
public class JpaCampoRegraCupomEntity {
    @Id
    private Long id;

    @Column(nullable = false, length = 50, unique = true, updatable = false)
    private String codigo;

    @Column(nullable = false, length = 20, updatable = false)
    private String entidade;

    @Column(nullable = false, length = 80, updatable = false)
    private String rotulo;

    @Column(name = "tipo_dado", nullable = false, length = 20, updatable = false)
    private String tipoDado;
}
