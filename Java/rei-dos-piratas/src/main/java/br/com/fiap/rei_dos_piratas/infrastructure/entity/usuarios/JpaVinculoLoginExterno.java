package br.com.fiap.rei_dos_piratas.infrastructure.entity.usuarios;

import br.com.fiap.rei_dos_piratas.domain.Enum.ProvedorIdentidade;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Embeddable
@Getter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
public class JpaVinculoLoginExterno {
    @Enumerated(EnumType.STRING)
    @Column(name = "provedor", nullable = false, length = 20)
    private ProvedorIdentidade provedor;

    @Column(name = "sujeito", nullable = false)
    private String sujeito;
}
