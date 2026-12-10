package br.com.fiap.rei_dos_piratas.infrastructure.config.rastreio;

import br.com.fiap.rei_dos_piratas.application.service.RastreioService;
import br.com.fiap.rei_dos_piratas.infrastructure.external_interface.feign.melhorenvio.TradutorEventoRastreio;
import br.com.fiap.rei_dos_piratas.infrastructure.external_interface.messaging.EventoRastreioListener;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Listener da fila de eventos de rastreio (webhook do Melhor Envio); só existe com SQS_ENABLED=true. */
@Configuration
@ConditionalOnProperty(name = "aws.sqs.enabled", havingValue = "true")
public class EventoRastreioListenerConfig {

    @Bean
    public EventoRastreioListener eventoRastreioListener(ObjectMapper objectMapper, RastreioService rastreioService) {
        return new EventoRastreioListener(new TradutorEventoRastreio(objectMapper), rastreioService);
    }
}
