package br.com.fiap.rei_dos_piratas.infrastructure.repository;

import br.com.fiap.rei_dos_piratas.infrastructure.entity.negocio.JpaEmailEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JpaEmailEntityRepository extends JpaRepository<JpaEmailEntity, Long> {
}
