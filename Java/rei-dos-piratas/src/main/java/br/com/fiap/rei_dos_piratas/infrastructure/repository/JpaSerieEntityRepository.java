package br.com.fiap.rei_dos_piratas.infrastructure.repository;

import br.com.fiap.rei_dos_piratas.infrastructure.entity.negocio.JpaSerieEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface JpaSerieEntityRepository extends JpaRepository<JpaSerieEntity, Long> {
    List<JpaSerieEntity> findAllByOrderByNomeBusca();
}
