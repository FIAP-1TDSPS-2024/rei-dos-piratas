package br.com.fiap.rei_dos_piratas.domain.exceptions;

/** Falha do provedor de e-mail (SMTP fora, autenticacao recusada, destinatario rejeitado). Responde 502. */
public class EnvioEmailException extends ApiExternaException {
    public EnvioEmailException(String message) {
        super(message);
    }
}
