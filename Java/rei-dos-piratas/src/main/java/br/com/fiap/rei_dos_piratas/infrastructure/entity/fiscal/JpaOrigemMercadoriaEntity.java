package br.com.fiap.rei_dos_piratas.infrastructure.entity.fiscal;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.NoArgsConstructor;

@NoArgsConstructor
@Entity
@Table(name = "ORIGENS_MERCADORIA")
public class JpaOrigemMercadoriaEntity extends JpaCodigoFiscalEntity {
}
