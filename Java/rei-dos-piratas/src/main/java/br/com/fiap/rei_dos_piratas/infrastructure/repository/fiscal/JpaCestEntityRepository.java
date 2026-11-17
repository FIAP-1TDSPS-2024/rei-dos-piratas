package br.com.fiap.rei_dos_piratas.infrastructure.repository.fiscal;

import br.com.fiap.rei_dos_piratas.infrastructure.entity.fiscal.JpaCestEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JpaCestEntityRepository extends JpaRepository<JpaCestEntity, Long> {
}
