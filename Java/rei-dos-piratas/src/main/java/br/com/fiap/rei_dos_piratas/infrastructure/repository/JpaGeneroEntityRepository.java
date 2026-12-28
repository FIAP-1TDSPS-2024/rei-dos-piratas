package br.com.fiap.rei_dos_piratas.infrastructure.repository;

import br.com.fiap.rei_dos_piratas.infrastructure.entity.negocio.JpaGeneroEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JpaGeneroEntityRepository extends JpaRepository<JpaGeneroEntity, Long> {
}
