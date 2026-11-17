package br.com.fiap.rei_dos_piratas.infrastructure.repository.fiscal;

import br.com.fiap.rei_dos_piratas.infrastructure.entity.fiscal.JpaNcmEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JpaNcmEntityRepository extends JpaRepository<JpaNcmEntity, Long> {
}
