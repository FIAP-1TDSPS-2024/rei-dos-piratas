package br.com.fiap.rei_dos_piratas.infrastructure.entity.fiscal;

import jakarta.persistence.Column;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Base das tabelas de códigos fiscais: o id é o número oficial (sem geração automática). */
@Getter
@Setter
@NoArgsConstructor
@MappedSuperclass
public abstract class JpaCodigoFiscalEntity {

    @Id
    private Long id;

    @Column(nullable = false, length = 150)
    private String nome;

    @Column(length = 500)
    private String descricao;
}
