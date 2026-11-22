package br.com.fiap.rei_dos_piratas.domain.exceptions;

import lombok.Getter;

/**
 * O emissor recusou os dados da nota (campo ausente ou fora do formato, ex.: NCM, CFOP, CSOSN).
 * A nota não foi criada: corrigir o cadastro fiscal e emitir de novo.
 */
@Getter
public class NotaFiscalInvalidaException extends RegraDeNegocioException {

    private final String codigo;
    private final String campo;

    public NotaFiscalInvalidaException(String message, String codigo, String campo) {
        super(message);
        this.codigo = codigo;
        this.campo = campo;
    }
}
