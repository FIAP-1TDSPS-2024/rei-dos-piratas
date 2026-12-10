package br.com.fiap.rei_dos_piratas.infrastructure.config.rastreio;

import br.com.fiap.rei_dos_piratas.application.service.DevolucaoService;
import br.com.fiap.rei_dos_piratas.application.service.EmailService;
import br.com.fiap.rei_dos_piratas.application.service.EventoExternoService;
import br.com.fiap.rei_dos_piratas.application.service.PedidoService;
import br.com.fiap.rei_dos_piratas.application.service.RastreioService;
import br.com.fiap.rei_dos_piratas.application.service.impl.RastreioServiceImpl;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RastreioServiceConfig {

    @Bean
    public RastreioService rastreioService(PedidoService pedidoService, DevolucaoService devolucaoService,
                                           EmailService emailService, EventoExternoService eventoExternoService) {
        return new RastreioServiceImpl(pedidoService, devolucaoService, emailService, eventoExternoService);
    }
}
