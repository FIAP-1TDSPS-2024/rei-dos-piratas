package br.com.fiap.rei_dos_piratas.infrastructure.external_interface.feign.sysvelox;

import br.com.fiap.rei_dos_piratas.domain.exceptions.NotaFiscalInvalidaException;
import br.com.fiap.rei_dos_piratas.infrastructure.external_interface.feign.sysvelox.dto.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Contrato do client da SysVelox: sobe o Feign real (com o Jackson do projeto) contra um WireMock
 * e verifica headers, JSON enviado e leitura das respostas, com os exemplos da documentação.
 */
@SpringBootTest
class NfeAppClientTest {

    private static final String CHAVE_API = "sk_test_chave-do-teste";

    @RegisterExtension
    static WireMockExtension sysvelox = WireMockExtension.newInstance().options(wireMockConfig().dynamicPort()).build();

    @DynamicPropertySource
    static void apontarParaOWireMock(DynamicPropertyRegistry registry) {
        registry.add("spring.cloud.openfeign.client.config.nfe-app.url", sysvelox::baseUrl);
        registry.add("app.nfe.api-key", () -> CHAVE_API);
    }

    @Autowired NfeAppClient client;
    private final ObjectMapper json = new ObjectMapper();

    private NfeRequestDto notaDeVenda() {
        var endereco = new NfeRequestDestinatarioEnderecoDto("Avenida Paulista", "123", null, "Bela Vista",
                "3550308", "São Paulo", "SP", "01001000");
        var destinatario = new NfeRequestDestinatarioDto("52998224725", "João Silva", endereco);
        var item = new NfeRequestItemDto("One Piece Vol. 1", "49030000", "5102", "UN", "102", "07", "07",
                0, null, 2, 3990L, null);
        return new NfeRequestDto("123e4567-e89b-12d3-a456-426614174000", List.of(item), destinatario,
                SysVeloxNfePaymentEnum.pix, null, 1500L, null, null, 0,
                new NfeRequestVolumesDto(1, "CAIXA", new BigDecimal("0.400"), new BigDecimal("0.500")),
                "Pedido 10", 1, 2, null, null, null);
    }

    private JsonNode corpoEnviado() throws Exception {
        return json.readTree(sysvelox.getAllServeEvents().getFirst().getRequest().getBodyAsString());
    }

    private void emissaoAceita() {
        sysvelox.stubFor(post(urlPathEqualTo("/v1/nfe")).willReturn(aResponse().withStatus(202)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"id\":\"nf_0123456789abcdef0123456789abcdef\",\"tipo\":\"nfe\",\"status\":\"processando\"}")));
    }

    @Test
    void emissaoEnviaAChaveDaApiEAChaveDeIdempotencia() {
        emissaoAceita();

        client.emitirNfe("nfe-pedido-10", notaDeVenda());

        sysvelox.verify(postRequestedFor(urlPathEqualTo("/v1/nfe"))
                .withHeader("Authorization", equalTo("Bearer " + CHAVE_API))
                .withHeader("Idempotency-Key", equalTo("nfe-pedido-10")));
    }

    @Test
    void emissaoLeARespostaDeAceite() {
        emissaoAceita();

        NfeResponseDto resposta = client.emitirNfe("nfe-pedido-10", notaDeVenda());

        assertThat(resposta.id()).isEqualTo("nf_0123456789abcdef0123456789abcdef");
        assertThat(resposta.tipo()).isEqualTo("nfe");
        assertThat(resposta.status()).isEqualTo(SysveloxNfeStatusEnum.PROCESSANDO);
    }

    @Test
    void itemVaiComNcmComoTextoEOrigemComoNumero() throws Exception {
        emissaoAceita();

        client.emitirNfe("nfe-pedido-10", notaDeVenda());

        JsonNode item = corpoEnviado().path("items").get(0);
        assertThat(item.path("ncm").isTextual()).isTrue();
        assertThat(item.path("ncm").asText()).isEqualTo("49030000");
        assertThat(item.path("origem_mercadoria").isInt()).isTrue();
        assertThat(item.path("unit_price_cents").asLong()).isEqualTo(3990L);
        assertThat(item.path("cst_pis").asText()).isEqualTo("07");
    }

    @Test
    void corpoUsaOsNomesDaApiEmSnakeCase() throws Exception {
        emissaoAceita();

        client.emitirNfe("nfe-pedido-10", notaDeVenda());

        JsonNode corpo = corpoEnviado();
        assertThat(corpo.path("company_id").asText()).isEqualTo("123e4567-e89b-12d3-a456-426614174000");
        assertThat(corpo.path("payment_method").asText()).isEqualTo("pix");
        assertThat(corpo.path("freight_cents").asLong()).isEqualTo(1500L);
        assertThat(corpo.path("modalidade_frete").asInt()).isZero();
        assertThat(corpo.path("ind_pres").asInt()).isEqualTo(2);
        assertThat(corpo.path("informacoes_complementares").asText()).isEqualTo("Pedido 10");
        assertThat(corpo.path("volumes").path("peso_bruto_kg").decimalValue()).isEqualByComparingTo("0.500");
        assertThat(corpo.path("destinatario").path("endereco").path("codigo_municipio").asText()).isEqualTo("3550308");
    }

    @Test
    void camposNulosNaoSaoEnviados() throws Exception {
        emissaoAceita();

        client.emitirNfe("nfe-pedido-10", notaDeVenda());

        JsonNode corpo = corpoEnviado();
        assertThat(corpo.has("discount_cents")).isFalse();
        assertThat(corpo.has("finalidade")).isFalse();
        assertThat(corpo.has("documento_referenciado")).isFalse();
        assertThat(corpo.path("items").get(0).has("cest")).isFalse();
        assertThat(corpo.path("destinatario").path("endereco").has("complemento")).isFalse();
    }

    @Test
    void consultaLeANotaAutorizada() {
        sysvelox.stubFor(get(urlPathEqualTo("/v1/notas/nf_1")).willReturn(okJson("""
                {"id":"nf_1","tipo":"nfe","status":"authorized","numero":820,"serie":4,
                 "chave_acesso":"35260545920661000173550040000008201880873311","protocolo":"135260000000001",
                 "simulado":true,"danfe_url":"https://api.sysvelox.com/v1/notas/nf_1/danfe","rejeicao":null}""")));

        NfeDocumentoResponseDto nota = client.consultarNfe("nf_1");

        assertThat(nota.status()).isEqualTo(SysveloxNfeStatusEnum.AUTHORIZED);
        assertThat(nota.numero()).isEqualTo(820);
        assertThat(nota.chaveAcesso()).isEqualTo("35260545920661000173550040000008201880873311");
        assertThat(nota.protocolo()).isEqualTo("135260000000001");
    }

    @Test
    void consultaLeARejeicaoDaSefaz() {
        sysvelox.stubFor(get(urlPathEqualTo("/v1/notas/nf_2")).willReturn(okJson("""
                {"id":"nf_2","tipo":"nfe","status":"rejected","rejeicao":{"codigo":"539","motivo":"Duplicidade de NF-e"}}""")));

        NfeDocumentoResponseDto nota = client.consultarNfe("nf_2");

        assertThat(nota.status()).isEqualTo(SysveloxNfeStatusEnum.REJECTED);
        assertThat(nota.rejeicao().codigo()).isEqualTo("539");
        assertThat(nota.rejeicao().motivo()).isEqualTo("Duplicidade de NF-e");
    }

    @Test
    void consultaAceitaTodosOsStatusDocumentados() {
        for (String status : List.of("processando", "processing", "authorized", "contingencia", "rejected", "error", "cancelled")) {
            sysvelox.stubFor(get(urlPathEqualTo("/v1/notas/nf_" + status))
                    .willReturn(okJson("{\"id\":\"nf_" + status + "\",\"status\":\"" + status + "\"}")));

            assertThat(client.consultarNfe("nf_" + status).status()).as(status).isNotNull();
        }
    }

    @Test
    void cancelamentoEnviaAJustificativaELeOResultado() throws Exception {
        sysvelox.stubFor(post(urlPathEqualTo("/v1/notas/nf_1/cancelamento")).willReturn(okJson(
                "{\"id\":\"nf_1\",\"status\":\"cancelled\",\"cancelado_em\":\"2026-11-21T10:00:00-03:00\"}")));

        NfeCancelamentoResponseDto resposta = client.cancelarNfe("nf_1",
                new NfeCancelamentoRequestDto("Pedido cancelado pelo cliente antes do envio"));

        assertThat(resposta.status()).isEqualTo(SysveloxNfeStatusEnum.CANCELLED);
        assertThat(resposta.canceladoEm()).isEqualTo("2026-11-21T10:00:00-03:00");
        assertThat(corpoEnviado().path("justificativa").asText()).isEqualTo("Pedido cancelado pelo cliente antes do envio");
    }

    @Test
    void baixaOXmlAutorizado() {
        String xml = "<nfeProc versao=\"4.00\"></nfeProc>";
        sysvelox.stubFor(get(urlPathEqualTo("/v1/notas/nf_1/xml")).willReturn(aResponse().withStatus(200)
                .withHeader("Content-Type", "application/xml").withBody(xml)));

        byte[] conteudo = client.baixarXml("nf_1");

        assertThat(new String(conteudo, StandardCharsets.UTF_8)).isEqualTo(xml);
    }

    @Test
    void baixaODanfeEmA4ComoPdf() {
        byte[] pdf = "%PDF-1.4 danfe".getBytes(StandardCharsets.US_ASCII);
        sysvelox.stubFor(get(urlPathEqualTo("/v1/notas/nf_1/danfe")).withQueryParam("tipo", equalTo("a4"))
                .willReturn(aResponse().withStatus(200).withHeader("Content-Type", "application/pdf").withBody(pdf)));

        byte[] conteudo = client.baixarDanfe("nf_1", SysveloxTipoDanfeEnum.A4);

        assertThat(conteudo).isEqualTo(pdf);
    }

    @Test
    void danfeAindaNaoDisponivelChegaTraduzido() {
        sysvelox.stubFor(get(urlPathEqualTo("/v1/notas/nf_1/danfe")).willReturn(aResponse().withStatus(404)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"error\":{\"code\":\"DANFE_NOT_AVAILABLE\",\"message\":\"Documento ainda não autorizado.\"}}")));

        assertThatThrownBy(() -> client.baixarDanfe("nf_1", SysveloxTipoDanfeEnum.A4))
                .isInstanceOf(br.com.fiap.rei_dos_piratas.domain.exceptions.ApiExternaException.class)
                .hasMessageContaining("DANFE_NOT_AVAILABLE");
    }

    @Test
    void erroDeValidacaoDaApiChegaTraduzido() {
        sysvelox.stubFor(post(urlPathEqualTo("/v1/nfe")).willReturn(aResponse().withStatus(422)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"error\":{\"code\":\"INVALID_NCM\",\"message\":\"O NCM informado é inválido.\",\"field\":\"items.0.ncm\"}}")));

        assertThatThrownBy(() -> client.emitirNfe("nfe-pedido-10", notaDeVenda()))
                .isInstanceOf(NotaFiscalInvalidaException.class);
    }
}
