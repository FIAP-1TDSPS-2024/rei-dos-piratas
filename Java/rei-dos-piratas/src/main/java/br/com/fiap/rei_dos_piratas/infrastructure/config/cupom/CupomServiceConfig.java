package br.com.fiap.rei_dos_piratas.infrastructure.config.cupom;

import br.com.fiap.rei_dos_piratas.domain.repository.GeneroRepository;
import br.com.fiap.rei_dos_piratas.application.service.CupomService;
import br.com.fiap.rei_dos_piratas.application.service.UsuarioAtualService;
import br.com.fiap.rei_dos_piratas.application.service.impl.CupomServiceImpl;
import br.com.fiap.rei_dos_piratas.domain.repository.CatalogoRegraCupomRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.CupomRepository;
import br.com.fiap.rei_dos_piratas.interfaces.controller.CupomController;
import br.com.fiap.rei_dos_piratas.interfaces.controller.impl.CupomControllerImpl;
import jakarta.validation.Validator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
public class CupomServiceConfig {

    @Bean
    public CupomService cupomService(CupomRepository repository, CatalogoRegraCupomRepository catalogo,
                                     GeneroRepository generos, UsuarioAtualService usuarioAtual, Validator validator) {
        return new CupomServiceImpl(repository, catalogo, generos, usuarioAtual, validator, Clock.systemUTC());
    }

    @Bean
    public CupomController cupomController(CupomService service) {
        return new CupomControllerImpl(service);
    }
}
