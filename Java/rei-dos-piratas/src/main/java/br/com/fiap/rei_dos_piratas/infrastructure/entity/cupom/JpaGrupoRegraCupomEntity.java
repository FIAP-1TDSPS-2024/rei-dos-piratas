package br.com.fiap.rei_dos_piratas.infrastructure.entity.cupom;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "GRUPOS_REGRA_CUPOM")
public class JpaGrupoRegraCupomEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cupom_id", nullable = false)
    private JpaCupomEntity cupom;

    @Column(nullable = false)
    private int ordem;

    @OneToMany(mappedBy = "grupo", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<JpaRegraCupomEntity> regras = new ArrayList<>();

    @Override
    public String toString() {
        return "JpaGrupoRegraCupomEntity[id=" + id + ", ordem=" + ordem + "]";
    }
}
