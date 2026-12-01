package br.com.fiap.rei_dos_piratas.infrastructure.config.fiscal;

import br.com.fiap.rei_dos_piratas.application.service.RastreioNfeService;
import br.com.fiap.rei_dos_piratas.infrastructure.external_interface.feign.sysvelox.TradutorEventoSysvelox;
import br.com.fiap.rei_dos_piratas.infrastructure.external_interface.messaging.EventoNfeListener;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Listener da fila de eventos de NF-e (webhook da SysVelox); só existe com SQS_ENABLED=true. */
@Configuration
@ConditionalOnProperty(name = "aws.sqs.enabled", havingValue = "true")
public class EventoNfeListenerConfig {

    @Bean
    public EventoNfeListener eventoNfeListener(ObjectMapper objectMapper, RastreioNfeService rastreioNfeService) {
        return new EventoNfeListener(objectMapper, new TradutorEventoSysvelox(), rastreioNfeService);
    }
}
