package br.com.fiap.rei_dos_piratas.infrastructure.external_interface.messaging;

import br.com.fiap.rei_dos_piratas.application.service.RastreioNfeService;
import br.com.fiap.rei_dos_piratas.infrastructure.external_interface.feign.sysvelox.TradutorEventoSysvelox;
import br.com.fiap.rei_dos_piratas.infrastructure.external_interface.feign.sysvelox.dto.EventoNfeDto;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.awspring.cloud.sqs.annotation.SqsListener;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class EventoNfeListener implements EventoListener {

    private final ObjectMapper objectMapper;
    private final TradutorEventoSysvelox tradutor;
    private final RastreioNfeService rastreioNfeService;

    public EventoNfeListener(ObjectMapper objectMapper, TradutorEventoSysvelox tradutor, RastreioNfeService rastreioNfeService) {
        this.objectMapper = objectMapper;
        this.tradutor = tradutor;
        this.rastreioNfeService = rastreioNfeService;
    }

    @Override
    @SqsListener(queueNames = "${aws.sqs.nfe.queue-name}")
    public void onMessage(String message){
        EventoNfeDto evento;
        try {
            evento = objectMapper.readValue(message, EventoNfeDto.class);
        } catch (JsonProcessingException e) {
            log.error("[ WEBHOOK NFE SYSVELOX - SQS ] Mensagem inválida descartada: {}", e.getOriginalMessage());
            return;
        }

        log.info("[ WEBHOOK NFE SYSVELOX - SQS ] Evento recebido: evento={}, documento={}", evento.event(), evento.documentId());
        tradutor.traduzir(evento)
                .ifPresent(eventoNfe -> rastreioNfeService.processarEvento(eventoNfe, message));
    }
}
