package br.com.fiap.rei_dos_piratas.infrastructure.config.fiscal;

import br.com.fiap.rei_dos_piratas.domain.repository.CatalogoFiscalRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.InformacaoFiscalRepository;
import br.com.fiap.rei_dos_piratas.infrastructure.repository.fiscal.*;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class InformacaoFiscalRepositoryConfig {

    @Bean
    public CatalogoFiscalRepository catalogoFiscalRepository(JpaNcmEntityRepository ncms, JpaCestEntityRepository cests,
                                                             JpaCfopEntityRepository cfops, JpaCsosnEntityRepository csosns,
                                                             JpaCstPisCofinsEntityRepository csts,
                                                             JpaOrigemMercadoriaEntityRepository origens,
                                                             JpaUnidadeComercialEntityRepository unidades) {
        return new CatalogoFiscalRepositoryImpl(ncms, cests, cfops, csosns, csts, origens, unidades);
    }

    @Bean
    public InformacaoFiscalRepository informacaoFiscalRepository(JpaInformacaoFiscalEntityRepository repository) {
        return new InformacaoFiscalRepositoryImpl(repository);
    }
}
