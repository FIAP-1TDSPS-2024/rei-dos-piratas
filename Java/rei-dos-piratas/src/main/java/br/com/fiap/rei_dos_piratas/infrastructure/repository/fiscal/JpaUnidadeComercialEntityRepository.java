package br.com.fiap.rei_dos_piratas.infrastructure.repository.fiscal;

import br.com.fiap.rei_dos_piratas.infrastructure.entity.fiscal.JpaUnidadeComercialEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JpaUnidadeComercialEntityRepository extends JpaRepository<JpaUnidadeComercialEntity, Long> {
}
