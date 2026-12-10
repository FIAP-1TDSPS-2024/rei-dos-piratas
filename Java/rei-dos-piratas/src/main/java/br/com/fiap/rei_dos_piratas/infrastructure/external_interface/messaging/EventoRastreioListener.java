package br.com.fiap.rei_dos_piratas.infrastructure.external_interface.messaging;

import br.com.fiap.rei_dos_piratas.application.service.RastreioService;
import br.com.fiap.rei_dos_piratas.infrastructure.external_interface.feign.melhorenvio.TradutorEventoRastreio;
import io.awspring.cloud.sqs.annotation.SqsListener;
import lombok.extern.slf4j.Slf4j;

/**
 * Webhook de rastreio do Melhor Envio (via SQS): uma Lambda valida o HMAC ({@code x-me-signature}) e publica o corpo
 * bruto na fila. Aqui só traduz para o domínio e repassa; falha do serviço sobe para a fila entregar de novo.
 */
@Slf4j
public class EventoRastreioListener implements EventoListener {

    private final TradutorEventoRastreio tradutor;
    private final RastreioService rastreioService;

    public EventoRastreioListener(TradutorEventoRastreio tradutor, RastreioService rastreioService) {
        this.tradutor = tradutor;
        this.rastreioService = rastreioService;
    }

    @Override
    @SqsListener(queueNames = "${aws.sqs.rastreio.queue-name}")
    public void onMessage(String message) {
        // O tradutor descarta (vazio + WARN) corpo inválido ou sem envio; nunca loga o corpo (nome e endereço)
        this.tradutor.traduzir(message).ifPresent(evento -> {
            log.info("[ WEBHOOK RASTREIO MELHOR ENVIO - SQS ] Evento recebido: evento={}, envio={}",
                    evento.tipoOriginal(), evento.envio());
            this.rastreioService.processarEvento(evento, message);
        });
    }
}
