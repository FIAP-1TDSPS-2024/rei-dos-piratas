package br.com.fiap.rei_dos_piratas.domain.repository;

import br.com.fiap.rei_dos_piratas.domain.entity.Email;

public interface EmailRepository {

    /** Grava um e-mail novo ou atualiza um existente (destinatario cliente ou funcionario). */
    Email salvar(Email email);

    /** @throws java.util.NoSuchElementException se o id nao existe */
    Email findById(Long id);
}
