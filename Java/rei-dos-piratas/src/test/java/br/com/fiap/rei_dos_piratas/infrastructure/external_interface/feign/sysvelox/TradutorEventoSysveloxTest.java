package br.com.fiap.rei_dos_piratas.infrastructure.external_interface.feign.sysvelox;

import br.com.fiap.rei_dos_piratas.domain.Enum.TipoEventoNfeEnum;
import br.com.fiap.rei_dos_piratas.domain.entity.fiscal.EventoNfe;
import br.com.fiap.rei_dos_piratas.infrastructure.external_interface.feign.sysvelox.dto.EventoNfeDto;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class TradutorEventoSysveloxTest {

    private static final String CHAVE = "35261145920661000173550010000001231000001234";
    private final TradutorEventoSysvelox tradutor = new TradutorEventoSysvelox();

    private EventoNfeDto evento(String tipo, String documento) {
        return new EventoNfeDto(tipo, documento, "emp_1", 123, 1, CHAVE, "135260000000001", null, null);
    }

    @Test
    void deveTraduzirAAutorizacao() {
        EventoNfe traduzido = tradutor.traduzir(evento("nfe.authorized", "nf_123")).orElseThrow();

        assertThat(traduzido.tipo()).isEqualTo(TipoEventoNfeEnum.AUTORIZADA);
        assertThat(traduzido.tipoOriginal()).isEqualTo("nfe.authorized");
        assertThat(traduzido.idDocumento()).isEqualTo("nf_123");
        assertThat(traduzido.numero()).isEqualTo(123);
        assertThat(traduzido.serie()).isEqualTo(1);
        assertThat(traduzido.chaveAcesso()).isEqualTo(CHAVE);
        assertThat(traduzido.protocolo()).isEqualTo("135260000000001");
    }

    @Test
    void deveTraduzirARejeicaoComCodigoEMotivo() {
        EventoNfeDto rejeitada = new EventoNfeDto("nfe.rejected", "nf_123", "emp_1", null, null, null, null,
                "778", "NCM inexistente");

        EventoNfe traduzido = tradutor.traduzir(rejeitada).orElseThrow();

        assertThat(traduzido.tipo()).isEqualTo(TipoEventoNfeEnum.REJEITADA);
        assertThat(traduzido.codigoRejeicao()).isEqualTo("778");
        assertThat(traduzido.motivoRejeicao()).isEqualTo("NCM inexistente");
    }

    @ParameterizedTest
    @CsvSource({"nfe.authorized,AUTORIZADA", "nfe.rejected,REJEITADA", "nfe.cancelled,CANCELADA"})
    void deveMapearOsTresEventosDeNfe(String tipo, TipoEventoNfeEnum esperado) {
        assertThat(tradutor.traduzir(evento(tipo, "nf_123"))).get().extracting(EventoNfe::tipo).isEqualTo(esperado);
    }

    @Test
    void eventoNuloEDescartado() {
        assertThat(tradutor.traduzir(null)).isEmpty();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"nfce.authorized", "nfe.unknown"})
    void eventoQueNaoProcessamosEDescartado(String tipo) {
        assertThat(tradutor.traduzir(evento(tipo, "nf_123"))).isEmpty();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"  "})
    void eventoSemDocumentoEDescartado(String documento) {
        assertThat(tradutor.traduzir(evento("nfe.authorized", documento))).isEmpty();
    }

    @Test
    void dtoLeOCorpoDoWebhookEmSnakeCaseIgnorandoCamposExtras() throws Exception {
        // Como o ObjectMapper da aplicação (SNAKE_CASE global); authorized_at e danfe_url são ignorados
        ObjectMapper mapper = new ObjectMapper().setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE);
        String corpo = """
                {"event":"nfe.authorized","document_id":"nf_123","company_id":"emp_1","number":123,"series":1,
                 "access_key":"%s","protocol":"135260000000001","authorized_at":"formato-nao-documentado",
                 "danfe_url":"https://api.sysvelox.com/v1/notas/nf_123/danfe"}
                """.formatted(CHAVE);

        EventoNfeDto dto = mapper.readValue(corpo, EventoNfeDto.class);

        assertThat(dto.documentId()).isEqualTo("nf_123");
        assertThat(dto.accessKey()).isEqualTo(CHAVE);
        assertThat(dto.number()).isEqualTo(123);
    }
}
