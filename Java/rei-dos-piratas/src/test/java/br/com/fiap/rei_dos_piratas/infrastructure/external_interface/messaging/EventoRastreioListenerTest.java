package br.com.fiap.rei_dos_piratas.infrastructure.external_interface.messaging;

import br.com.fiap.rei_dos_piratas.application.service.RastreioService;
import br.com.fiap.rei_dos_piratas.domain.Enum.TipoEventoRastreio;
import br.com.fiap.rei_dos_piratas.domain.entity.EventoRastreio;
import br.com.fiap.rei_dos_piratas.infrastructure.external_interface.feign.melhorenvio.TradutorEventoRastreio;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/** Webhook de rastreio do Melhor Envio vindo da fila (a Lambda já validou o HMAC). */
class EventoRastreioListenerTest {

    private static final String ENVIO = "123e4567-e89b-12d3-a456-426614174010";

    private RastreioService rastreioService;
    private EventoRastreioListener listener;

    @BeforeEach
    void setUp() {
        rastreioService = mock(RastreioService.class);
        // Mesmo naming global do projeto (snake_case)
        ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules()
                .setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE);
        listener = new EventoRastreioListener(new TradutorEventoRastreio(objectMapper), rastreioService);
    }

    @Test
    void mensagemDoMelhorEnvioChegaAoServicoComoEventoDeDominioEComOCorpoBruto() {
        // Arrange
        String mensagem = """
                {"event":"order.posted","data":{"id":"%s","status":"posted","tracking":"BR123"}}
                """.formatted(ENVIO);

        // Act
        listener.onMessage(mensagem);

        // Assert
        ArgumentCaptor<EventoRastreio> captor = ArgumentCaptor.forClass(EventoRastreio.class);
        verify(rastreioService).processarEvento(captor.capture(), eq(mensagem));
        assertThat(captor.getValue().tipo()).isEqualTo(TipoEventoRastreio.POSTADO);
        assertThat(captor.getValue().envio()).isEqualTo(UUID.fromString(ENVIO));
        assertThat(captor.getValue().codigoRastreio()).isEqualTo("BR123");
    }

    @Test
    void mensagemSemIdDoEnvioNaoChegaAoServico() {
        listener.onMessage("""
                {"event":"order.posted","data":{"status":"posted"}}
                """);

        verifyNoInteractions(rastreioService);
    }

    @Test
    void mensagemInvalidaNaoLancaExcecaoNemChegaAoServico() {
        assertThatCode(() -> listener.onMessage("isto não é json")).doesNotThrowAnyException();

        verifyNoInteractions(rastreioService);
    }

    @Test
    void falhaNoProcessamentoSobeParaAFilaEntregarDeNovo() {
        doThrow(new IllegalStateException("banco fora")).when(rastreioService).processarEvento(any(), any());

        assertThatThrownBy(() -> listener.onMessage("""
                {"event":"order.delivered","data":{"id":"%s","status":"delivered"}}
                """.formatted(ENVIO))).isInstanceOf(IllegalStateException.class);
    }
}
