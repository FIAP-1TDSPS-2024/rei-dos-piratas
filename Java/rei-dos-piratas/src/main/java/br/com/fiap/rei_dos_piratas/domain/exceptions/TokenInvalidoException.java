package br.com.fiap.rei_dos_piratas.domain.exceptions;

/** Token de uso unico inexistente, expirado, ja usado ou invalidado por um mais novo. */
public class TokenInvalidoException extends RegraDeNegocioException {
    public TokenInvalidoException() {
        super("O link é inválido ou expirou. Peça um novo link.");
    }
}
