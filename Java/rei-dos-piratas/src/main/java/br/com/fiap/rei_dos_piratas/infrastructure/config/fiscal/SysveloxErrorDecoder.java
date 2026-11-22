package br.com.fiap.rei_dos_piratas.infrastructure.config.fiscal;

import br.com.fiap.rei_dos_piratas.domain.exceptions.ApiExternaException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.NotaFiscalInvalidaException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.NotaFiscalSemRespostaException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import feign.Response;
import feign.codec.ErrorDecoder;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * Traduz os erros HTTP da SysVelox em exceções de domínio.
 * Formato de erro da API: {"error": {"code": "...", "message": "...", "field": "..."}}.
 *
 * <ul>
 *   <li>422 de validação (MISSING_FIELD, INVALID_*): {@link NotaFiscalInvalidaException}, a nota não foi criada;</li>
 *   <li>409 DOCUMENT_NOT_CANCELLABLE e 422 CANCELLATION_REJECTED/INVALID_JUSTIFICATION: {@link RegraDeNegocioException};</li>
 *   <li>429 e 5xx: {@link NotaFiscalSemRespostaException}, pode repetir com a mesma Idempotency-Key;</li>
 *   <li>o resto (400, 401, 402, 403, 404, 409 IDEMPOTENCY_KEY_REUSED): {@link ApiExternaException}, configuração ou bug nosso.</li>
 * </ul>
 * O corpo da requisição (CPF e endereço do cliente) nunca é logado: só método, status, código e campo.
 */
@Slf4j
public class SysveloxErrorDecoder implements ErrorDecoder {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private record CorpoErro(String codigo, String mensagem, String campo) {}

    @Override
    public Exception decode(String methodKey, Response response) {
        int status = response.status();
        CorpoErro erro = extrairCorpo(response);

        log.error("[NFE] Erro na chamada '{}' — HTTP {}: código={} campo={}", methodKey, status, erro.codigo(), erro.campo());

        if (status == 429 || status >= 500) {
            return new NotaFiscalSemRespostaException(
                    "Emissor de nota fiscal indisponível no momento (HTTP " + status + "). Tente novamente em instantes.");
        }
        if ("DOCUMENT_NOT_CANCELLABLE".equals(erro.codigo())) {
            return new RegraDeNegocioException("A nota fiscal não pode ser cancelada: só notas autorizadas são canceladas.");
        }
        if ("CANCELLATION_REJECTED".equals(erro.codigo()) || "INVALID_JUSTIFICATION".equals(erro.codigo())) {
            return new RegraDeNegocioException("Cancelamento da nota fiscal recusado: " + erro.mensagem());
        }
        if (status == 422) {
            return new NotaFiscalInvalidaException("Dados da nota fiscal recusados pelo emissor: " + erro.mensagem(),
                    erro.codigo(), erro.campo());
        }
        if (status == 401) {
            return new ApiExternaException("Emissor de nota fiscal recusou a chave da API (inválida ou ausente). Verifique a configuração.");
        }
        return new ApiExternaException("Erro na API do emissor de nota fiscal (HTTP " + status + ", código "
                + erro.codigo() + "): " + erro.mensagem());
    }

    private CorpoErro extrairCorpo(Response response) {
        if (response.body() == null) {
            return new CorpoErro(null, "sem corpo na resposta", null);
        }
        try (InputStream corpo = response.body().asInputStream()) {
            String texto = new String(corpo.readAllBytes(), StandardCharsets.UTF_8);
            if (texto.isBlank()) {
                return new CorpoErro(null, "sem corpo na resposta", null);
            }
            try {
                JsonNode erro = OBJECT_MAPPER.readTree(texto).path("error");
                if (erro.isObject()) {
                    return new CorpoErro(texto(erro, "code"), texto(erro, "message"), texto(erro, "field"));
                }
            } catch (IOException naoEJson) {
                // segue com o texto bruto, limitado
            }
            return new CorpoErro(null, texto.length() > 300 ? texto.substring(0, 300) + "..." : texto, null);
        } catch (IOException e) {
            log.warn("[NFE] Não foi possível ler o corpo da resposta de erro.", e);
            return new CorpoErro(null, "não foi possível ler o corpo da resposta", null);
        }
    }

    private static String texto(JsonNode no, String campo) {
        return no.hasNonNull(campo) ? no.get(campo).asText() : null;
    }
}
