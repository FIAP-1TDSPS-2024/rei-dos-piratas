package br.com.fiap.rei_dos_piratas.domain.repository;

import br.com.fiap.rei_dos_piratas.domain.entity.LoginExternoPendente;

import java.util.Optional;
import java.util.UUID;

public interface LoginExternoPendenteRepository {
    /** Grava o pendente, substituindo outro do mesmo provedor e sujeito. Exige transacao. */
    void salvar(LoginExternoPendente pendente);

    /** Busca com bloqueio, para que o token seja consumido uma vez so. Exige transacao. */
    Optional<LoginExternoPendente> findByTokenHashParaAtualizar(String tokenHash);

    void remover(UUID id);
}
