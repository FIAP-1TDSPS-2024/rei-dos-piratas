package br.com.fiap.rei_dos_piratas.application.service.impl;

import br.com.fiap.rei_dos_piratas.application.service.EventoExternoService;
import br.com.fiap.rei_dos_piratas.application.service.NotaFiscalService;
import br.com.fiap.rei_dos_piratas.application.service.RastreioNfeService;
import br.com.fiap.rei_dos_piratas.domain.Enum.OrigemEventoEnum;
import br.com.fiap.rei_dos_piratas.domain.entity.EventoExterno;
import br.com.fiap.rei_dos_piratas.domain.entity.fiscal.EventoNfe;
import lombok.extern.slf4j.Slf4j;

import java.util.Optional;

/**
 * Eventos de NF-e da SysVelox (chegam pela fila SQS): idempotência pelo {@code EventoExterno} e aplicação na nota
 * pelo {@link NotaFiscalService}. A chave é documento + evento, porque o webhook não traz id do evento.
 * Documento que não é de nenhuma nota nossa é concluído sem erro; falha de processamento marca o evento e sobe,
 * para a fila entregar de novo.
 */
@Slf4j
public class RastreioNfeServiceImpl implements RastreioNfeService {

    private final NotaFiscalService notaFiscalService;
    private final EventoExternoService eventoExternoService;

    public RastreioNfeServiceImpl(NotaFiscalService notaFiscalService, EventoExternoService eventoExternoService) {
        this.notaFiscalService = notaFiscalService;
        this.eventoExternoService = eventoExternoService;
    }

    @Override
    public void processarEvento(EventoNfe evento, String payload) {
        if (evento == null) {
            log.warn("[NFE-EVENTO] Evento de nota fiscal nulo ignorado");
            return;
        }

        Optional<EventoExterno> registro = this.eventoExternoService.iniciarProcessamento(
                OrigemEventoEnum.SYSVELOX, evento.chaveIdempotencia(), evento.tipoOriginal(), payload);
        if (registro.isEmpty()) {
            return;
        }

        try {
            log.info("[NFE-EVENTO] Processando evento {} do documento {}", evento.tipoOriginal(), evento.idDocumento());
            this.notaFiscalService.processarEvento(evento);
            this.eventoExternoService.concluir(registro.get().getId());
        } catch (RuntimeException e) {
            log.error("[NFE-EVENTO] Falha ao processar o evento {} do documento {}",
                    evento.tipoOriginal(), evento.idDocumento(), e);
            this.eventoExternoService.falhar(registro.get().getId());
            throw e;
        }
    }
}
