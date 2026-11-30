package br.com.fiap.rei_dos_piratas.infrastructure.config.fiscal;

import br.com.fiap.rei_dos_piratas.domain.gateway.GatewayNfe;
import br.com.fiap.rei_dos_piratas.infrastructure.external_interface.feign.sysvelox.GatewayNfeSysVelox;
import br.com.fiap.rei_dos_piratas.infrastructure.external_interface.feign.sysvelox.NfeAppClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class GatewayNfeConfig {

    @Bean
    public GatewayNfe gatewayNfe(NfeAppClient nfeAppClient, @Value("${app.nfe.company-id:}") String companyId) {
        return new GatewayNfeSysVelox(nfeAppClient, companyId);
    }
}
