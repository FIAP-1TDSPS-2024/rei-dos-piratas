package br.com.fiap.rei_dos_piratas.infrastructure.config.fiscal;

import br.com.fiap.rei_dos_piratas.application.service.InformacaoFiscalService;
import br.com.fiap.rei_dos_piratas.application.service.impl.InformacaoFiscalServiceImpl;
import br.com.fiap.rei_dos_piratas.domain.repository.CatalogoFiscalRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.InformacaoFiscalRepository;
import br.com.fiap.rei_dos_piratas.interfaces.controller.InformacaoFiscalController;
import br.com.fiap.rei_dos_piratas.interfaces.controller.impl.InformacaoFiscalControllerImpl;
import jakarta.validation.Validator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class InformacaoFiscalServiceConfig {

    @Bean
    public InformacaoFiscalService informacaoFiscalService(InformacaoFiscalRepository repository,
                                                          CatalogoFiscalRepository catalogo, Validator validator) {
        return new InformacaoFiscalServiceImpl(repository, catalogo, validator);
    }

    @Bean
    public InformacaoFiscalController informacaoFiscalController(InformacaoFiscalService service) {
        return new InformacaoFiscalControllerImpl(service);
    }
}
