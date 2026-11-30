package br.com.fiap.rei_dos_piratas.infrastructure.entity.endereco;

import jakarta.persistence.*;
import lombok.*;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Entity
@Table(name = "CIDADES")
public class JpaCidadeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 50)
    private String cidadeNome;

    @ManyToOne()
    private JpaEstadoEntity estado;

    @Column(length = 7)
    private String codigoIbge;

    public JpaCidadeEntity(Long id, String cidadeNome, JpaEstadoEntity estado) {
        this(id, cidadeNome, estado, null);
    }
}
