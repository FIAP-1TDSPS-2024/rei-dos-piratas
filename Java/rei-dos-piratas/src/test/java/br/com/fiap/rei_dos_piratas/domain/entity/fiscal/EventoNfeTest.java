package br.com.fiap.rei_dos_piratas.domain.entity.fiscal;

import br.com.fiap.rei_dos_piratas.domain.Enum.StatusNotaFiscalEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.TipoEventoNfeEnum;
import br.com.fiap.rei_dos_piratas.domain.gateway.SituacaoNotaFiscal;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class EventoNfeTest {

    private static final String CHAVE = "35261145920661000173550010000001231000001234";

    @Test
    void autorizacaoViraSituacaoAutorizadaComOsDadosDaNota() {
        EventoNfe evento = new EventoNfe(TipoEventoNfeEnum.AUTORIZADA, "nfe.authorized", "nf_123",
                123, 1, CHAVE, "135260000000001", null, null);

        SituacaoNotaFiscal situacao = evento.situacao();

        assertThat(situacao.idDocumento()).isEqualTo("nf_123");
        assertThat(situacao.status()).isEqualTo(StatusNotaFiscalEnum.AUTORIZADA);
        assertThat(situacao.numero()).isEqualTo(123);
        assertThat(situacao.serie()).isEqualTo(1);
        assertThat(situacao.chaveAcesso()).isEqualTo(CHAVE);
        assertThat(situacao.protocolo()).isEqualTo("135260000000001");
    }

    @Test
    void rejeicaoViraSituacaoRejeitadaComCodigoEMotivo() {
        EventoNfe evento = new EventoNfe(TipoEventoNfeEnum.REJEITADA, "nfe.rejected", "nf_123",
                null, null, null, null, "778", "NCM inexistente");

        SituacaoNotaFiscal situacao = evento.situacao();

        assertThat(situacao.status()).isEqualTo(StatusNotaFiscalEnum.REJEITADA);
        assertThat(situacao.codigoRejeicao()).isEqualTo("778");
        assertThat(situacao.motivoRejeicao()).isEqualTo("NCM inexistente");
    }

    @Test
    void cancelamentoViraSituacaoCancelada() {
        EventoNfe evento = new EventoNfe(TipoEventoNfeEnum.CANCELADA, "nfe.cancelled", "nf_123",
                null, null, CHAVE, "135260000000002", null, null);

        assertThat(evento.situacao().status()).isEqualTo(StatusNotaFiscalEnum.CANCELADA);
    }

    @Test
    void chaveDeIdempotenciaUneDocumentoEEvento() {
        // O webhook da SysVelox não tem id do evento: a mesma entrega repetida tem o mesmo documento e evento
        EventoNfe evento = new EventoNfe(TipoEventoNfeEnum.CANCELADA, "nfe.cancelled", "nf_123",
                null, null, null, null, null, null);

        assertThat(evento.chaveIdempotencia()).isEqualTo("nf_123:nfe.cancelled");
    }
}
