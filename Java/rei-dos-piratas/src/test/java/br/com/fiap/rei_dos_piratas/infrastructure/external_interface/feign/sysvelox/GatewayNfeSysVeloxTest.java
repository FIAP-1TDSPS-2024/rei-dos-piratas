package br.com.fiap.rei_dos_piratas.infrastructure.external_interface.feign.sysvelox;

import br.com.fiap.rei_dos_piratas.domain.Enum.StatusNotaFiscalEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.TipoPagamentoEnum;
import br.com.fiap.rei_dos_piratas.domain.exceptions.NotaFiscalSemRespostaException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import br.com.fiap.rei_dos_piratas.domain.gateway.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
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
 * Contrato do adaptador GatewayNfe → SysVelox: Feign real contra WireMock. Verifica a tradução da solicitação
 * de domínio para o JSON da API e das respostas para os records de domínio.
 */
@SpringBootTest
class GatewayNfeSysVeloxTest {

    private static final String COMPANY_ID = "123e4567-e89b-12d3-a456-426614174000";
    private static final String CHAVE_ORIGINAL = "35260545920661000173550040000008201880873311";

    @RegisterExtension
    static WireMockExtension sysvelox = WireMockExtension.newInstance().options(wireMockConfig().dynamicPort()).build();

    @DynamicPropertySource
    static void apontarParaOWireMock(DynamicPropertyRegistry registry) {
        registry.add("spring.cloud.openfeign.client.config.nfe-app.url", sysvelox::baseUrl);
        // Timeout curto só no teste, para simular o emissor sem responder
        registry.add("spring.cloud.openfeign.client.config.nfe-app.read-timeout", () -> "1500");
        registry.add("app.nfe.company-id", () -> COMPANY_ID);
    }

    @Autowired GatewayNfe gateway;
    private final ObjectMapper json = new ObjectMapper();

    private static DestinatarioNotaFiscal destinatario() {
        return new DestinatarioNotaFiscal("52998224725", "João Silva", "Avenida Paulista", "123", null,
                "Bela Vista", "3550308", "São Paulo", "SP", "01001000");
    }

    private static ItemNotaFiscal item() {
        return new ItemNotaFiscal("One Piece Vol. 1", "49030000", "5102", "UN", "102", "49", "49", 0, null,
                2, new BigDecimal("39.90"));
    }

    private static SolicitacaoNotaFiscal venda(TipoPagamentoEnum pagamento) {
        return new SolicitacaoNotaFiscal("nfe-pedido-10", false, null, destinatario(), List.of(item()),
                new BigDecimal("15.00"), pagamento, 0, 1, 2, "Pedido 10",
                new VolumeNotaFiscal(1, "CAIXA", new BigDecimal("0.400"), new BigDecimal("0.500")));
    }

    private static SolicitacaoNotaFiscal devolucao() {
        return new SolicitacaoNotaFiscal("nfe-devolucao-7", true, CHAVE_ORIGINAL, destinatario(), List.of(item()),
                null, TipoPagamentoEnum.PIX, null, null, null, "Devolução do pedido 10", null);
    }

    private void emissaoAceita() {
        sysvelox.stubFor(post(urlPathEqualTo("/v1/nfe")).willReturn(aResponse().withStatus(202)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"id\":\"nf_0123456789abcdef\",\"tipo\":\"nfe\",\"status\":\"processando\"}")));
    }

    private JsonNode corpoEnviado() throws Exception {
        return json.readTree(sysvelox.getAllServeEvents().getFirst().getRequest().getBodyAsString());
    }

    // ---- Emissão ----

    @Test
    void emissaoUsaAChaveDeIdempotenciaDaSolicitacao() {
        emissaoAceita();

        gateway.emitir(venda(TipoPagamentoEnum.PIX));

        sysvelox.verify(postRequestedFor(urlPathEqualTo("/v1/nfe")).withHeader("Idempotency-Key", equalTo("nfe-pedido-10")));
    }

    @Test
    void emissaoDevolveOIdDoDocumentoEmProcessamento() {
        emissaoAceita();

        NotaFiscalAceita aceite = gateway.emitir(venda(TipoPagamentoEnum.PIX));

        assertThat(aceite.idDocumento()).isEqualTo("nf_0123456789abcdef");
        assertThat(aceite.status()).isEqualTo(StatusNotaFiscalEnum.PROCESSANDO);
    }

    @Test
    void emissaoEnviaACompanyIdDaConfiguracao() throws Exception {
        emissaoAceita();

        gateway.emitir(venda(TipoPagamentoEnum.PIX));

        assertThat(corpoEnviado().path("company_id").asText()).isEqualTo(COMPANY_ID);
    }

    @Test
    void itemSemDescontoNaoEnviaODesconto() throws Exception {
        emissaoAceita();

        gateway.emitir(venda(TipoPagamentoEnum.PIX));

        assertThat(corpoEnviado().path("items").get(0).has("discount_cents")).isFalse();
        assertThat(corpoEnviado().has("discount_cents")).isFalse();
    }

    @Test
    void descontoDoItemVaiEmCentavosNoProprioItem() throws Exception {
        emissaoAceita();
        ItemNotaFiscal comDesconto = new ItemNotaFiscal("One Piece Vol. 1", "49030000", "5102", "UN", "102", "49",
                "49", 0, null, 2, new BigDecimal("39.90"), new BigDecimal("7.98"));

        gateway.emitir(new SolicitacaoNotaFiscal("nfe-pedido-10", false, null, destinatario(), List.of(comDesconto),
                new BigDecimal("15.00"), TipoPagamentoEnum.PIX, 0, 1, 2, "Pedido 10", null));

        JsonNode corpo = corpoEnviado();
        assertThat(corpo.path("items").get(0).path("discount_cents").asLong()).isEqualTo(798L);
        assertThat(corpo.path("items").get(0).path("unit_price_cents").asLong()).isEqualTo(3990L);
        assertThat(corpo.has("discount_cents")).isFalse();
    }

    @Test
    void emissaoConverteOsValoresParaCentavos() throws Exception {
        emissaoAceita();

        gateway.emitir(venda(TipoPagamentoEnum.PIX));

        JsonNode corpo = corpoEnviado();
        assertThat(corpo.path("items").get(0).path("unit_price_cents").asLong()).isEqualTo(3990L);
        assertThat(corpo.path("freight_cents").asLong()).isEqualTo(1500L);
    }

    @Test
    void emissaoEnviaOsCodigosFiscaisDoItem() throws Exception {
        emissaoAceita();

        gateway.emitir(venda(TipoPagamentoEnum.PIX));

        JsonNode item = corpoEnviado().path("items").get(0);
        assertThat(item.path("description").asText()).isEqualTo("One Piece Vol. 1");
        assertThat(item.path("ncm").asText()).isEqualTo("49030000");
        assertThat(item.path("cfop").asText()).isEqualTo("5102");
        assertThat(item.path("unit").asText()).isEqualTo("UN");
        assertThat(item.path("csosn").asText()).isEqualTo("102");
        assertThat(item.path("cst_pis").asText()).isEqualTo("49");
        assertThat(item.path("cst_cofins").asText()).isEqualTo("49");
        assertThat(item.path("origem_mercadoria").asInt()).isZero();
        assertThat(item.path("quantity").asInt()).isEqualTo(2);
        assertThat(item.has("cest")).isFalse();
    }

    @Test
    void emissaoEnviaDestinatarioIndicadoresEVolumes() throws Exception {
        emissaoAceita();

        gateway.emitir(venda(TipoPagamentoEnum.PIX));

        JsonNode corpo = corpoEnviado();
        JsonNode endereco = corpo.path("destinatario").path("endereco");
        assertThat(corpo.path("destinatario").path("documento").asText()).isEqualTo("52998224725");
        assertThat(endereco.path("codigo_municipio").asText()).isEqualTo("3550308");
        assertThat(endereco.path("municipio_nome").asText()).isEqualTo("São Paulo");
        assertThat(endereco.path("uf").asText()).isEqualTo("SP");
        assertThat(corpo.path("modalidade_frete").asInt()).isZero();
        assertThat(corpo.path("ind_final").asInt()).isEqualTo(1);
        assertThat(corpo.path("ind_pres").asInt()).isEqualTo(2);
        assertThat(corpo.path("informacoes_complementares").asText()).isEqualTo("Pedido 10");
        assertThat(corpo.path("volumes").path("quantidade").asInt()).isEqualTo(1);
        assertThat(corpo.path("volumes").path("peso_bruto_kg").decimalValue()).isEqualByComparingTo("0.500");
    }

    @ParameterizedTest
    @CsvSource({"PIX,pix", "BOLETO,boleto", "CREDIT_CARD,cartao_credito"})
    void emissaoDeVendaTraduzAFormaDePagamento(TipoPagamentoEnum tipo, String esperado) throws Exception {
        sysvelox.resetAll();
        emissaoAceita();

        gateway.emitir(venda(tipo));

        assertThat(corpoEnviado().path("payment_method").asText()).isEqualTo(esperado);
    }

    @Test
    void emissaoDeVendaNaoEnviaCamposDeDevolucao() throws Exception {
        emissaoAceita();

        gateway.emitir(venda(TipoPagamentoEnum.PIX));

        JsonNode corpo = corpoEnviado();
        assertThat(corpo.has("finalidade")).isFalse();
        assertThat(corpo.has("documento_referenciado")).isFalse();
    }

    @Test
    void emissaoDeDevolucaoEnviaFinalidade4ANotaReferenciadaESemPagamento() throws Exception {
        emissaoAceita();

        gateway.emitir(devolucao());

        JsonNode corpo = corpoEnviado();
        assertThat(corpo.path("finalidade").asInt()).isEqualTo(4);
        assertThat(corpo.path("documento_referenciado").asText()).isEqualTo(CHAVE_ORIGINAL);
        assertThat(corpo.path("payment_method").asText()).isEqualTo("sem_pagamento");
        assertThat(corpo.has("freight_cents")).isFalse();
    }

    @Test
    void precoComFracaoDeCentavoNaoEhEnviado() {
        SolicitacaoNotaFiscal solicitacao = new SolicitacaoNotaFiscal("nfe-pedido-11", false, null, destinatario(),
                List.of(new ItemNotaFiscal("Item", "49030000", "5102", "UN", "102", "49", "49", 0, null, 1,
                        new BigDecimal("39.905"))),
                null, TipoPagamentoEnum.PIX, null, null, null, null, null);

        assertThatThrownBy(() -> gateway.emitir(solicitacao)).isInstanceOf(RegraDeNegocioException.class);
        assertThat(sysvelox.getAllServeEvents()).isEmpty();
    }

    @Test
    void emissorQueNaoRespondeViraSemResposta() {
        sysvelox.stubFor(post(urlPathEqualTo("/v1/nfe")).willReturn(aResponse().withStatus(202).withFixedDelay(3000)));

        assertThatThrownBy(() -> gateway.emitir(venda(TipoPagamentoEnum.PIX)))
                .isInstanceOf(NotaFiscalSemRespostaException.class);
    }

    // ---- Consulta ----

    @Test
    void consultaTraduzANotaAutorizada() {
        sysvelox.stubFor(get(urlPathEqualTo("/v1/notas/nf_1")).willReturn(okJson("""
                {"id":"nf_1","tipo":"nfe","status":"authorized","numero":820,"serie":4,
                 "chave_acesso":"%s","protocolo":"135260000000001"}""".formatted(CHAVE_ORIGINAL))));

        SituacaoNotaFiscal situacao = gateway.consultar("nf_1");

        assertThat(situacao.idDocumento()).isEqualTo("nf_1");
        assertThat(situacao.status()).isEqualTo(StatusNotaFiscalEnum.AUTORIZADA);
        assertThat(situacao.numero()).isEqualTo(820);
        assertThat(situacao.serie()).isEqualTo(4);
        assertThat(situacao.chaveAcesso()).isEqualTo(CHAVE_ORIGINAL);
        assertThat(situacao.protocolo()).isEqualTo("135260000000001");
    }

    @Test
    void consultaTraduzARejeicao() {
        sysvelox.stubFor(get(urlPathEqualTo("/v1/notas/nf_2")).willReturn(okJson("""
                {"id":"nf_2","status":"rejected","rejeicao":{"codigo":"539","motivo":"Duplicidade de NF-e"}}""")));

        SituacaoNotaFiscal situacao = gateway.consultar("nf_2");

        assertThat(situacao.status()).isEqualTo(StatusNotaFiscalEnum.REJEITADA);
        assertThat(situacao.codigoRejeicao()).isEqualTo("539");
        assertThat(situacao.motivoRejeicao()).isEqualTo("Duplicidade de NF-e");
    }

    @ParameterizedTest
    @CsvSource({"processando,PROCESSANDO", "processing,PROCESSANDO", "contingencia,CONTINGENCIA",
            "error,ERRO", "cancelled,CANCELADA"})
    void consultaTraduzOsDemaisStatus(String statusApi, StatusNotaFiscalEnum esperado) {
        sysvelox.stubFor(get(urlPathEqualTo("/v1/notas/nf_" + statusApi))
                .willReturn(okJson("{\"id\":\"nf_" + statusApi + "\",\"status\":\"" + statusApi + "\"}")));

        assertThat(gateway.consultar("nf_" + statusApi).status()).isEqualTo(esperado);
    }

    // ---- Cancelamento e documentos ----

    @Test
    void cancelamentoEnviaAJustificativaEDevolveCancelada() throws Exception {
        sysvelox.stubFor(post(urlPathEqualTo("/v1/notas/nf_1/cancelamento"))
                .willReturn(okJson("{\"id\":\"nf_1\",\"status\":\"cancelled\"}")));

        NotaFiscalCancelada cancelada = gateway.cancelar("nf_1", "Pedido cancelado antes do envio");

        assertThat(cancelada.idDocumento()).isEqualTo("nf_1");
        assertThat(cancelada.status()).isEqualTo(StatusNotaFiscalEnum.CANCELADA);
        assertThat(corpoEnviado().path("justificativa").asText()).isEqualTo("Pedido cancelado antes do envio");
    }

    @Test
    void baixaOXmlAutorizado() {
        sysvelox.stubFor(get(urlPathEqualTo("/v1/notas/nf_1/xml")).willReturn(aResponse().withStatus(200)
                .withHeader("Content-Type", "application/xml").withBody("<nfeProc/>")));

        assertThat(new String(gateway.baixarXml("nf_1"), StandardCharsets.UTF_8)).isEqualTo("<nfeProc/>");
    }

    @Test
    void baixaODanfeSempreEmA4() {
        byte[] pdf = "%PDF-1.4".getBytes(StandardCharsets.US_ASCII);
        sysvelox.stubFor(get(urlPathEqualTo("/v1/notas/nf_1/danfe")).withQueryParam("tipo", equalTo("a4"))
                .willReturn(aResponse().withStatus(200).withHeader("Content-Type", "application/pdf").withBody(pdf)));

        assertThat(gateway.baixarDanfe("nf_1")).isEqualTo(pdf);
    }
}
