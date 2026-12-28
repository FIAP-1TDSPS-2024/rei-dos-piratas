package br.com.fiap.rei_dos_piratas.infrastructure.config.produto;

import jakarta.persistence.EntityManager;
import org.hibernate.dialect.PostgreSQLDialect;
import org.hibernate.engine.spi.SessionFactoryImplementor;
import br.com.fiap.rei_dos_piratas.domain.repository.GeneroRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.ProdutoRepository;
import br.com.fiap.rei_dos_piratas.infrastructure.repository.Impl.GeneroRepositoryImpl;
import br.com.fiap.rei_dos_piratas.infrastructure.repository.JpaGeneroEntityRepository;
import br.com.fiap.rei_dos_piratas.infrastructure.repository.Impl.ProdutoRepositoryImpl;
import br.com.fiap.rei_dos_piratas.infrastructure.repository.JpaProdutoEntityRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ProdutoRepositoryConfig {

    @Bean
    public ProdutoRepository produtoRepository(JpaProdutoEntityRepository jpaProdutoEntityRepository, EntityManager em) {
        boolean postgresql = em.getEntityManagerFactory().unwrap(SessionFactoryImplementor.class)
                .getJdbcServices().getDialect() instanceof PostgreSQLDialect;
        return new ProdutoRepositoryImpl(jpaProdutoEntityRepository, em, postgresql);
    }

    @Bean
    public GeneroRepository generoRepository(JpaGeneroEntityRepository jpaGeneroEntityRepository) {
        return new GeneroRepositoryImpl(jpaGeneroEntityRepository);
    }
}
