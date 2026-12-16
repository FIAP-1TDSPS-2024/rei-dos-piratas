package br.com.fiap.rei_dos_piratas.infrastructure.entity.cupom;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Catálogo dos operadores de regra de cupom (somente leitura; só migration altera). */
@Getter
@NoArgsConstructor
@Entity
@Table(name = "OPERADORES_REGRA_CUPOM")
public class JpaOperadorRegraCupomEntity {
    @Id
    private Long id;

    @Column(nullable = false, length = 30, unique = true, updatable = false)
    private String codigo;

    @Column(nullable = false, length = 60, updatable = false)
    private String rotulo;
}
