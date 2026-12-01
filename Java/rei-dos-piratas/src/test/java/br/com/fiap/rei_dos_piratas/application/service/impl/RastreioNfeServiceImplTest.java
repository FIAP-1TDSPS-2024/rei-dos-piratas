package br.com.fiap.rei_dos_piratas.application.service.impl;

import br.com.fiap.rei_dos_piratas.application.service.EventoExternoService;
import br.com.fiap.rei_dos_piratas.application.service.NotaFiscalService;
import br.com.fiap.rei_dos_piratas.domain.Enum.OrigemEventoEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.TipoEventoNfeEnum;
import br.com.fiap.rei_dos_piratas.domain.entity.EventoExterno;
import br.com.fiap.rei_dos_piratas.domain.entity.fiscal.EventoNfe;
import br.com.fiap.rei_dos_piratas.domain.exceptions.NotaFiscalSemRespostaException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Idempotência dos eventos de NF-e (EventoExterno) e delegação ao serviço de notas. */
class RastreioNfeServiceImplTest {

    private NotaFiscalService notaFiscalService;
    private EventoExternoService eventoExternoService;
    private RastreioNfeServiceImpl service;

    private final EventoNfe evento = new EventoNfe(TipoEventoNfeEnum.AUTORIZADA, "nfe.authorized", "nf_123",
            123, 1, "35261145920661000173550010000001231000001234", "135260000000001", null, null);

    @BeforeEach
    void setUp() {
        notaFiscalService = mock(NotaFiscalService.class);
        eventoExternoService = mock(EventoExternoService.class);
        service = new RastreioNfeServiceImpl(notaFiscalService, eventoExternoService);

        EventoExterno registro = new EventoExterno(77L, OrigemEventoEnum.SYSVELOX, "nf_123:nfe.authorized",
                "nfe.authorized", LocalDateTime.now(), null, "{}", 1, null);
        when(eventoExternoService.iniciarProcessamento(any(), any(), any(), any())).thenReturn(Optional.of(registro));
        when(notaFiscalService.processarEvento(any())).thenReturn(true);
    }

    @Test
    void eventoNovoEAplicadoNaNotaEConcluido() {
        service.processarEvento(evento, "{}");

        verify(eventoExternoService).iniciarProcessamento(OrigemEventoEnum.SYSVELOX, "nf_123:nfe.authorized",
                "nfe.authorized", "{}");
        verify(notaFiscalService).processarEvento(evento);
        verify(eventoExternoService).concluir(77L);
    }

    @Test
    void eventoDuplicadoNaoEProcessadoDeNovo() {
        when(eventoExternoService.iniciarProcessamento(any(), any(), any(), any())).thenReturn(Optional.empty());

        service.processarEvento(evento, "{}");

        verifyNoInteractions(notaFiscalService);
    }

    @Test
    void documentoQueNaoENossoEConcluidoSemErro() {
        when(notaFiscalService.processarEvento(any())).thenReturn(false);

        assertThatCode(() -> service.processarEvento(evento, "{}")).doesNotThrowAnyException();

        verify(eventoExternoService).concluir(77L);
        verify(eventoExternoService, never()).falhar(any());
    }

    @Test
    void falhaNoProcessamentoMarcaOEventoEPropagaParaAFilaReentregar() {
        when(notaFiscalService.processarEvento(any())).thenThrow(new NotaFiscalSemRespostaException("sem resposta"));

        assertThatThrownBy(() -> service.processarEvento(evento, "{}")).isInstanceOf(NotaFiscalSemRespostaException.class);

        verify(eventoExternoService).falhar(77L);
        verify(eventoExternoService, never()).concluir(any());
    }

    @Test
    void eventoNuloEIgnorado() {
        service.processarEvento(null, "{}");

        verifyNoInteractions(eventoExternoService, notaFiscalService);
    }
}
