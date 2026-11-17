package br.com.fiap.rei_dos_piratas.infrastructure.entity.fiscal;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "UNIDADES_COMERCIAIS")
public class JpaUnidadeComercialEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 6, unique = true)
    private String sigla;

    @Column(nullable = false, length = 60)
    private String nome;

    @Column(length = 500)
    private String descricao;
}
