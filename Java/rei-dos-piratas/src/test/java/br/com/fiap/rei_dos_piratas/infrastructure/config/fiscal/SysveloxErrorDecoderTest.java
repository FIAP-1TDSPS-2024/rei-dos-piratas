package br.com.fiap.rei_dos_piratas.infrastructure.config.fiscal;

import br.com.fiap.rei_dos_piratas.domain.exceptions.ApiExternaException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.NotaFiscalInvalidaException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.NotaFiscalSemRespostaException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import feign.Request;
import feign.Response;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class SysveloxErrorDecoderTest {

    private static final String EMITIR = "NfeAppClient#emitirNfe(String,NfeRequestDto)";
    private static final String CANCELAR = "NfeAppClient#cancelarNfe(String,NfeCancelamentoRequestDto)";

    private final SysveloxErrorDecoder decoder = new SysveloxErrorDecoder();

    private Response resposta(int status, String corpo) {
        Request request = Request.create(Request.HttpMethod.POST, "/v1/nfe", Map.of(), null, StandardCharsets.UTF_8, null);
        return Response.builder().status(status).reason("erro").request(request).headers(Map.of())
                .body(corpo, StandardCharsets.UTF_8).build();
    }

    private static String erro(String codigo, String mensagem, String campo) {
        String field = campo == null ? "" : ",\"field\":\"" + campo + "\"";
        return "{\"error\":{\"code\":\"" + codigo + "\",\"message\":\"" + mensagem + "\"" + field + "}}";
    }

    @Test
    void erro422DeValidacaoDeveVirarNotaFiscalInvalidaComCodigoECampo() {
        Exception e = decoder.decode(EMITIR, resposta(422, erro("INVALID_NCM", "O NCM informado é inválido.", "items.0.ncm")));

        assertThat(e).isInstanceOf(NotaFiscalInvalidaException.class).hasMessageContaining("O NCM informado é inválido.");
        NotaFiscalInvalidaException invalida = (NotaFiscalInvalidaException) e;
        assertThat(invalida.getCodigo()).isEqualTo("INVALID_NCM");
        assertThat(invalida.getCampo()).isEqualTo("items.0.ncm");
    }

    @Test
    void cancelamentoRejeitadoPelaSefazDeveVirarRegraDeNegocioComOMotivo() {
        Exception e = decoder.decode(CANCELAR, resposta(422, erro("CANCELLATION_REJECTED", "Prazo de cancelamento superior ao previsto", null)));

        assertThat(e).isExactlyInstanceOf(RegraDeNegocioException.class).hasMessageContaining("Prazo de cancelamento");
    }

    @Test
    void documentoNaoCancelavelDeveVirarRegraDeNegocio() {
        Exception e = decoder.decode(CANCELAR, resposta(409, erro("DOCUMENT_NOT_CANCELLABLE", "Documento não está autorizado.", null)));

        assertThat(e).isExactlyInstanceOf(RegraDeNegocioException.class);
    }

    @Test
    void chaveDeIdempotenciaReutilizadaDeveVirarErroDeIntegracao() {
        Exception e = decoder.decode(EMITIR, resposta(409, erro("IDEMPOTENCY_KEY_REUSED", "Chave já usada com outro corpo.", null)));

        assertThat(e).isExactlyInstanceOf(ApiExternaException.class).hasMessageContaining("IDEMPOTENCY_KEY_REUSED");
    }

    @Test
    void chaveDaApiInvalidaDeveVirarErroDeIntegracaoDeConfiguracao() {
        Exception e = decoder.decode(EMITIR, resposta(401, ""));

        assertThat(e).isExactlyInstanceOf(ApiExternaException.class).hasMessageContaining("chave");
    }

    @Test
    void franquiaEsgotadaDeveVirarErroDeIntegracao() {
        Exception e = decoder.decode(EMITIR, resposta(402, erro("FRANCHISE_EXCEEDED", "Franquia mensal esgotada.", null)));

        assertThat(e).isExactlyInstanceOf(ApiExternaException.class).hasMessageContaining("FRANCHISE_EXCEEDED");
    }

    @Test
    void limiteDeRequisicoesDeveVirarSemResposta() {
        Exception e = decoder.decode(EMITIR, resposta(429, erro("RATE_LIMIT_EXCEEDED", "Limite por minuto.", null)));

        assertThat(e).isInstanceOf(NotaFiscalSemRespostaException.class);
    }

    @Test
    void falhaInternaDoEmissorDeveVirarSemResposta() {
        Exception e = decoder.decode(EMITIR, resposta(503, "<html>indisponível</html>"));

        assertThat(e).isInstanceOf(NotaFiscalSemRespostaException.class);
    }

    @Test
    void corpoQueNaoEJsonNaoQuebraATraducao() {
        Exception e = decoder.decode(EMITIR, resposta(400, "texto qualquer"));

        assertThat(e).isExactlyInstanceOf(ApiExternaException.class);
    }
}
