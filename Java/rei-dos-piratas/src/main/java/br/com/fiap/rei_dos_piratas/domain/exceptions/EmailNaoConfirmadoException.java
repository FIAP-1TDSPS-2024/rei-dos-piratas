package br.com.fiap.rei_dos_piratas.domain.exceptions;

/** Cliente cadastrado com senha que ainda nao confirmou o e-mail: o login e recusado (403). */
public class EmailNaoConfirmadoException extends RuntimeException {
    public EmailNaoConfirmadoException() {
        super("Confirme seu e-mail para entrar. Enviamos um link para o endereço cadastrado.");
    }
}
