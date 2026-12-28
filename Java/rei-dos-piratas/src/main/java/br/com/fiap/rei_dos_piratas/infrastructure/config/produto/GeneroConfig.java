package br.com.fiap.rei_dos_piratas.infrastructure.config.produto;

import br.com.fiap.rei_dos_piratas.application.service.GeneroService;
import br.com.fiap.rei_dos_piratas.application.service.impl.GeneroServiceImpl;
import br.com.fiap.rei_dos_piratas.domain.repository.GeneroRepository;
import br.com.fiap.rei_dos_piratas.interfaces.controller.GeneroController;
import br.com.fiap.rei_dos_piratas.interfaces.controller.impl.GeneroControllerImpl;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class GeneroConfig {

    @Bean
    public GeneroService generoService(GeneroRepository repository) {
        return new GeneroServiceImpl(repository);
    }

    @Bean
    public GeneroController generoController(GeneroService service) {
        return new GeneroControllerImpl(service);
    }
}
