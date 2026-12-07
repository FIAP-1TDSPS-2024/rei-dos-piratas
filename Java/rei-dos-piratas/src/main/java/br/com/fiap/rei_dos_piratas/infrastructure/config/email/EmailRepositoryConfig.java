package br.com.fiap.rei_dos_piratas.infrastructure.config.email;

import br.com.fiap.rei_dos_piratas.domain.repository.EmailRepository;
import br.com.fiap.rei_dos_piratas.infrastructure.repository.Impl.EmailRepositoryImpl;
import br.com.fiap.rei_dos_piratas.infrastructure.repository.JpaClienteEntityRepository;
import br.com.fiap.rei_dos_piratas.infrastructure.repository.JpaEmailEntityRepository;
import br.com.fiap.rei_dos_piratas.infrastructure.repository.JpaFuncionarioEntityRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class EmailRepositoryConfig {

    @Bean
    public EmailRepository emailRepository(JpaEmailEntityRepository emails,
                                           JpaClienteEntityRepository clientes,
                                           JpaFuncionarioEntityRepository funcionarios) {
        return new EmailRepositoryImpl(emails, clientes, funcionarios);
    }
}
