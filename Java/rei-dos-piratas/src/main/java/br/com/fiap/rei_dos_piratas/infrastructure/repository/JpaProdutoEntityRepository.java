package br.com.fiap.rei_dos_piratas.infrastructure.repository;

import br.com.fiap.rei_dos_piratas.infrastructure.entity.negocio.JpaProdutoEntity;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface JpaProdutoEntityRepository extends JpaRepository<JpaProdutoEntity, Long>,
        JpaSpecificationExecutor<JpaProdutoEntity> {

    /** Um nome por autor, mesmo que os produtos o escrevam com acentos ou maiúsculas diferentes. */
    @Query("""
            SELECT MIN(p.autor) FROM JpaProdutoEntity p
            WHERE p.ativo = true AND p.autorBusca LIKE :trecho ESCAPE '!'
            GROUP BY p.autorBusca ORDER BY p.autorBusca""")
    List<String> autoresAtivos(@Param("trecho") String trecho, Limit limite);
}
