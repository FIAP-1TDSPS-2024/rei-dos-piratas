package br.com.fiap.rei_dos_piratas.domain.exceptions;

/** Login externo pendente inexistente, expirado, ja usado ou de outra etapa. */
public class LoginExternoPendenteInvalidoException extends RegraDeNegocioException {
    public LoginExternoPendenteInvalidoException() {
        super("O login com Google expirou. Entre com o Google novamente.");
    }
}
