package br.com.fiap.rei_dos_piratas.domain.entity;

import br.com.fiap.rei_dos_piratas.domain.Enum.TipoEventoRastreio;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class EventoRastreioTest {

    private static final UUID ENVIO = UUID.fromString("123e4567-e89b-12d3-a456-426614174010");

    @Test
    void chaveDeIdempotenciaJuntaEnvioEEventoPorqueOWebhookNaoTemIdDoEvento() {
        // Arrange
        EventoRastreio evento = new EventoRastreio(TipoEventoRastreio.POSTADO, "order.posted", ENVIO,
                "posted", "ORD-1", "BR123", null, null);

        // Act
        String chave = evento.chaveIdempotencia();

        // Assert
        assertThat(chave).isEqualTo("123e4567-e89b-12d3-a456-426614174010:order.posted");
    }

    @Test
    void eventosDiferentesDoMesmoEnvioTemChavesDiferentes() {
        EventoRastreio postado = new EventoRastreio(TipoEventoRastreio.POSTADO, "order.posted", ENVIO,
                "posted", null, null, null, null);
        EventoRastreio entregue = new EventoRastreio(TipoEventoRastreio.ENTREGUE, "order.delivered", ENVIO,
                "delivered", null, null, null, null);

        assertThat(postado.chaveIdempotencia()).isNotEqualTo(entregue.chaveIdempotencia());
    }
}
