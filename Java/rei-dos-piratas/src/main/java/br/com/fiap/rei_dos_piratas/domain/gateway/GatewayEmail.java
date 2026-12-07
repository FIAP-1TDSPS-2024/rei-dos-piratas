package br.com.fiap.rei_dos_piratas.domain.gateway;

/** Provedor de envio de e-mail (SMTP hoje). */
public interface GatewayEmail {

    /** @throws br.com.fiap.rei_dos_piratas.domain.exceptions.EnvioEmailException se o provedor recusar ou falhar */
    void enviar(MensagemEmail mensagem);
}
