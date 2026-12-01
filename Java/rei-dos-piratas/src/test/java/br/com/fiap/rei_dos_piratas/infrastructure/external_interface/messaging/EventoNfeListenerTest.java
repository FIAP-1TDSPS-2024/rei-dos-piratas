package br.com.fiap.rei_dos_piratas.infrastructure.external_interface.messaging;

import br.com.fiap.rei_dos_piratas.application.service.RastreioNfeService;
import br.com.fiap.rei_dos_piratas.domain.Enum.TipoEventoNfeEnum;
import br.com.fiap.rei_dos_piratas.domain.entity.fiscal.EventoNfe;
import br.com.fiap.rei_dos_piratas.domain.exceptions.NotaFiscalSemRespostaException;
import br.com.fiap.rei_dos_piratas.infrastructure.external_interface.feign.sysvelox.TradutorEventoSysvelox;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class EventoNfeListenerTest {

    private RastreioNfeService rastreioNfeService;
    private EventoNfeListener listener;

    @BeforeEach
    void setUp() {
        rastreioNfeService = mock(RastreioNfeService.class);
        // Mesmo naming global do projeto (snake_case)
        ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules()
                .setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE);
        listener = new EventoNfeListener(objectMapper, new TradutorEventoSysvelox(), rastreioNfeService);
    }

    @Test
    void mensagemDaSysveloxChegaAoServicoComoEventoDeDominio() {
        String mensagem = """
                {"event":"nfe.rejected","document_id":"nf_123","company_id":"emp_1",
                 "reject_code":"778","reject_reason":"NCM inexistente"}
                """;

        listener.onMessage(mensagem);

        ArgumentCaptor<EventoNfe> captor = ArgumentCaptor.forClass(EventoNfe.class);
        verify(rastreioNfeService).processarEvento(captor.capture(), eq(mensagem));
        assertThat(captor.getValue().tipo()).isEqualTo(TipoEventoNfeEnum.REJEITADA);
        assertThat(captor.getValue().idDocumento()).isEqualTo("nf_123");
        assertThat(captor.getValue().motivoRejeicao()).isEqualTo("NCM inexistente");
    }

    @Test
    void eventoIgnoradoPeloTradutorNaoChegaAoServico() {
        listener.onMessage("""
                {"event":"nfce.authorized","document_id":"nf_123"}
                """);

        verifyNoInteractions(rastreioNfeService);
    }

    @Test
    void mensagemInvalidaNaoLancaExcecaoNemChegaAoServico() {
        assertThatCode(() -> listener.onMessage("isto não é json")).doesNotThrowAnyException();

        verifyNoInteractions(rastreioNfeService);
    }

    @Test
    void falhaNoProcessamentoSobeParaAFilaEntregarDeNovo() {
        doThrow(new NotaFiscalSemRespostaException("sem resposta")).when(rastreioNfeService).processarEvento(any(), any());

        assertThatThrownBy(() -> listener.onMessage("""
                {"event":"nfe.authorized","document_id":"nf_123"}
                """)).isInstanceOf(NotaFiscalSemRespostaException.class);
    }
}
