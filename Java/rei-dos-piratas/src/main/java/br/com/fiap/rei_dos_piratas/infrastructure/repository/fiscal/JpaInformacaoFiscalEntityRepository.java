package br.com.fiap.rei_dos_piratas.infrastructure.repository.fiscal;

import br.com.fiap.rei_dos_piratas.infrastructure.entity.fiscal.JpaInformacaoFiscalEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface JpaInformacaoFiscalEntityRepository extends JpaRepository<JpaInformacaoFiscalEntity, Long> {

    boolean existsByNomeIgnoreCaseAndIdNot(String nome, Long id);

    boolean existsByNomeIgnoreCase(String nome);

    @Query("select count(p) from JpaProdutoEntity p where p.informacaoFiscal.id = :id")
    long contarProdutos(Long id);
}
