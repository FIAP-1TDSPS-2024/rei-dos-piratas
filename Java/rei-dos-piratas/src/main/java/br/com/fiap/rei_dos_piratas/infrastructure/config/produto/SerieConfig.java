package br.com.fiap.rei_dos_piratas.infrastructure.config.produto;

import br.com.fiap.rei_dos_piratas.application.service.SerieService;
import br.com.fiap.rei_dos_piratas.application.service.impl.SerieServiceImpl;
import br.com.fiap.rei_dos_piratas.domain.repository.SerieRepository;
import br.com.fiap.rei_dos_piratas.infrastructure.repository.Impl.SerieRepositoryImpl;
import br.com.fiap.rei_dos_piratas.infrastructure.repository.JpaSerieEntityRepository;
import br.com.fiap.rei_dos_piratas.interfaces.controller.SerieController;
import br.com.fiap.rei_dos_piratas.interfaces.controller.impl.SerieControllerImpl;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SerieConfig {

    @Bean
    public SerieRepository serieRepository(JpaSerieEntityRepository repository) {
        return new SerieRepositoryImpl(repository);
    }

    @Bean
    public SerieService serieService(SerieRepository repository) {
        return new SerieServiceImpl(repository);
    }

    @Bean
    public SerieController serieController(SerieService service) {
        return new SerieControllerImpl(service);
    }
}
