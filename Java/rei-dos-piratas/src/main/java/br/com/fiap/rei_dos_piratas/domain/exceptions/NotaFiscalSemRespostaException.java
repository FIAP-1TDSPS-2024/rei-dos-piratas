package br.com.fiap.rei_dos_piratas.domain.exceptions;

/**
 * O emissor de nota fiscal não deu resposta conclusiva (limite de requisições, falha interna, SEFAZ fora).
 * Pode ser repetida com a mesma Idempotency-Key, que não duplica a nota.
 */
public class NotaFiscalSemRespostaException extends ApiExternaException {
    public NotaFiscalSemRespostaException(String message) {
        super(message);
    }
}
