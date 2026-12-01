package br.com.fiap.rei_dos_piratas.infrastructure.external_interface.feign.sysvelox;

import br.com.fiap.rei_dos_piratas.domain.Enum.TipoEventoNfeEnum;
import br.com.fiap.rei_dos_piratas.domain.entity.fiscal.EventoNfe;
import br.com.fiap.rei_dos_piratas.infrastructure.external_interface.feign.sysvelox.dto.EventoNfeDto;
import lombok.extern.slf4j.Slf4j;

import java.util.Map;
import java.util.Optional;

/**
 * Traduz o webhook de NF-e da SysVelox para o evento de domínio. O que não dá para processar (evento nulo,
 * desconhecido ou sem documento) é descartado com log {@code WARN}, sem exceção: a exceção faria a mensagem
 * ser reprocessada sem fim.
 */
@Slf4j
public class TradutorEventoSysvelox {

    private static final Map<String, TipoEventoNfeEnum> EVENTOS = Map.of(
            "nfe.authorized", TipoEventoNfeEnum.AUTORIZADA,
            "nfe.rejected", TipoEventoNfeEnum.REJEITADA,
            "nfe.cancelled", TipoEventoNfeEnum.CANCELADA);

    public Optional<EventoNfe> traduzir(EventoNfeDto evento) {
        if (evento == null) {
            log.warn("[SYSVELOX-EVENTO] Evento de nota fiscal nulo ignorado");
            return Optional.empty();
        }
        TipoEventoNfeEnum tipo = evento.event() == null ? null : EVENTOS.get(evento.event());
        if (tipo == null) {
            log.warn("[SYSVELOX-EVENTO] Tipo de evento não processado ignorado: event={}, documento={}",
                    evento.event(), evento.documentId());
            return Optional.empty();
        }
        if (evento.documentId() == null || evento.documentId().isBlank()) {
            log.warn("[SYSVELOX-EVENTO] Evento {} sem documento ignorado", evento.event());
            return Optional.empty();
        }

        return Optional.of(new EventoNfe(
                tipo,
                evento.event(),
                evento.documentId(),
                evento.number(),
                evento.series(),
                evento.accessKey(),
                evento.protocol(),
                evento.rejectCode(),
                evento.rejectReason()));
    }
}
