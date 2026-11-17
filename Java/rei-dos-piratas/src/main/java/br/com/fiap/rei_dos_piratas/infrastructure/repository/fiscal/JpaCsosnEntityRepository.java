package br.com.fiap.rei_dos_piratas.infrastructure.repository.fiscal;

import br.com.fiap.rei_dos_piratas.infrastructure.entity.fiscal.JpaCsosnEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JpaCsosnEntityRepository extends JpaRepository<JpaCsosnEntity, Long> {
}
