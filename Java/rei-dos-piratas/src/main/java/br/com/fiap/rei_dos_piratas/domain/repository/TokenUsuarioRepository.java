package br.com.fiap.rei_dos_piratas.domain.repository;

import br.com.fiap.rei_dos_piratas.domain.Enum.FinalidadeToken;
import br.com.fiap.rei_dos_piratas.domain.entity.TokenUsuario;

import java.util.List;
import java.util.Optional;

public interface TokenUsuarioRepository {
    /** Grava um token novo ou o uso/invalidacao de um existente. */
    TokenUsuario salvar(TokenUsuario token);

    /** Busca com bloqueio, para que o token seja aceito uma vez so. Exige transacao. */
    Optional<TokenUsuario> findByHashParaAtualizar(String tokenHash);

    List<TokenUsuario> findNaoUsados(Long clienteId, FinalidadeToken finalidade);

    Optional<TokenUsuario> findMaisRecente(Long clienteId, FinalidadeToken finalidade);
}
