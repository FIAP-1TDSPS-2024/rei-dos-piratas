package br.com.fiap.rei_dos_piratas.infrastructure.config.produto;

import br.com.fiap.rei_dos_piratas.domain.repository.SerieRepository;
import br.com.fiap.rei_dos_piratas.application.service.ProdutoService;
import br.com.fiap.rei_dos_piratas.application.service.impl.ProdutoServiceImpl;
import br.com.fiap.rei_dos_piratas.domain.entity.EnderecoPublicoImagens;
import br.com.fiap.rei_dos_piratas.domain.gateway.GatewayArquivo;
import br.com.fiap.rei_dos_piratas.domain.repository.GeneroRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.ProdutoRepository;
import jakarta.validation.Validator;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ProdutoServiceConfig {

    @Bean
    public ProdutoService produtoService(ProdutoRepository repository, Validator validator, GatewayArquivo gatewayArquivo,
                                         br.com.fiap.rei_dos_piratas.domain.repository.InformacaoFiscalRepository informacoesFiscais,
                                         GeneroRepository generos, SerieRepository series,
                                         EnderecoPublicoImagens enderecoImagens) {
        return new ProdutoServiceImpl(repository, validator, gatewayArquivo, informacoesFiscais, generos, series, enderecoImagens);
    }

    /** Sem IMAGENS_URL_BASE, usa o endereço do próprio bucket (que precisa permitir leitura pública de produtos/*). */
    @Bean
    public EnderecoPublicoImagens enderecoPublicoImagens(
            @Value("${aws.s3.imagens-url-base:}") String urlBase,
            @Value("${aws.s3.bucket-name:}") String bucket,
            @Value("${spring.cloud.aws.region.static:sa-east-1}") String regiao) {
        String doBucket = bucket.isBlank() ? "" : "https://" + bucket.trim() + ".s3." + regiao + ".amazonaws.com";
        return new EnderecoPublicoImagens(urlBase.isBlank() ? doBucket : urlBase);
    }
}
