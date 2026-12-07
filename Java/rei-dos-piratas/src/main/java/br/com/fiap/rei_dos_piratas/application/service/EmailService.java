package br.com.fiap.rei_dos_piratas.application.service;

import br.com.fiap.rei_dos_piratas.domain.entity.Email;
import br.com.fiap.rei_dos_piratas.domain.entity.SolicitacaoEmail;

public interface EmailService {

    /**
     * Monta o HTML pelo modelo do tipo, grava o e-mail, envia fora de transacao e registra a data do envio.
     *
     * @return o e-mail gravado, com a data de envio
     * @throws br.com.fiap.rei_dos_piratas.domain.exceptions.EnvioEmailException se o provedor falhar
     *         (o e-mail fica gravado sem data de envio)
     */
    Email enviar(SolicitacaoEmail solicitacao);
}
