package br.com.fiap.rei_dos_piratas.infrastructure.config.produto;

import br.com.fiap.rei_dos_piratas.domain.repository.SerieRepository;
import br.com.fiap.rei_dos_piratas.application.service.ProdutoService;
import br.com.fiap.rei_dos_piratas.application.service.impl.ProdutoServiceImpl;
import br.com.fiap.rei_dos_piratas.domain.gateway.GatewayArquivo;
import br.com.fiap.rei_dos_piratas.domain.repository.GeneroRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.ProdutoRepository;
import jakarta.validation.Validator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ProdutoServiceConfig {

    @Bean
    public ProdutoService produtoService(ProdutoRepository repository, Validator validator, GatewayArquivo gatewayArquivo,
                                         br.com.fiap.rei_dos_piratas.domain.repository.InformacaoFiscalRepository informacoesFiscais,
                                         GeneroRepository generos, SerieRepository series) {
        return new ProdutoServiceImpl(repository, validator, gatewayArquivo, informacoesFiscais, generos, series);
    }
}
