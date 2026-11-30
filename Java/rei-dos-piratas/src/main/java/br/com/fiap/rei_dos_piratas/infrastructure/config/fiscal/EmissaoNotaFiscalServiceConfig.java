package br.com.fiap.rei_dos_piratas.infrastructure.config.fiscal;

import br.com.fiap.rei_dos_piratas.application.service.EmissaoNotaFiscalService;
import br.com.fiap.rei_dos_piratas.application.service.impl.EmissaoNotaFiscalServiceImpl;
import br.com.fiap.rei_dos_piratas.domain.entity.fiscal.RegraNotaFiscal;
import br.com.fiap.rei_dos_piratas.domain.gateway.ExecutorTransacional;
import br.com.fiap.rei_dos_piratas.domain.gateway.GatewayNfe;
import br.com.fiap.rei_dos_piratas.domain.repository.DadosEmpresaRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.PedidoRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class EmissaoNotaFiscalServiceConfig {

    /** Padrões provisórios no properties (0 e 2, D-05/D-06); vazio: não é enviado e vale o padrão do emissor. */
    @Bean
    public RegraNotaFiscal regraNotaFiscal(@Value("${app.nfe.modalidade-frete:}") Integer modalidadeFrete,
                                           @Value("${app.nfe.indicador-presenca:}") Integer indicadorPresenca) {
        return new RegraNotaFiscal(modalidadeFrete, indicadorPresenca);
    }

    @Bean
    public EmissaoNotaFiscalService emissaoNotaFiscalService(PedidoRepository pedidoRepository,
                                                             DadosEmpresaRepository dadosEmpresaRepository,
                                                             GatewayNfe gatewayNfe,
                                                             ExecutorTransacional executorTransacional,
                                                             RegraNotaFiscal regraNotaFiscal) {
        return new EmissaoNotaFiscalServiceImpl(pedidoRepository, dadosEmpresaRepository, gatewayNfe,
                executorTransacional, regraNotaFiscal);
    }
}
