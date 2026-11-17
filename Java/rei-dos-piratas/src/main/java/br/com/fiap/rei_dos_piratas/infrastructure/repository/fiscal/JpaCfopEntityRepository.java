package br.com.fiap.rei_dos_piratas.infrastructure.repository.fiscal;

import br.com.fiap.rei_dos_piratas.infrastructure.entity.fiscal.JpaCfopEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JpaCfopEntityRepository extends JpaRepository<JpaCfopEntity, Long> {
}
