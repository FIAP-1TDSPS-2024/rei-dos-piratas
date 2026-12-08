package br.com.fiap.rei_dos_piratas.infrastructure.repository.Impl;

import br.com.fiap.rei_dos_piratas.domain.Enum.FinalidadeToken;
import br.com.fiap.rei_dos_piratas.domain.entity.TokenUsuario;
import br.com.fiap.rei_dos_piratas.domain.repository.TokenUsuarioRepository;
import br.com.fiap.rei_dos_piratas.infrastructure.entity.usuarios.JpaTokenUsuarioEntity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;

@Repository
@Transactional(readOnly = true)
public class TokenUsuarioRepositoryImpl implements TokenUsuarioRepository {
    private final EntityManager em;

    public TokenUsuarioRepositoryImpl(EntityManager em) {
        this.em = em;
    }

    @Override
    @Transactional
    public TokenUsuario salvar(TokenUsuario token) {
        JpaTokenUsuarioEntity entity = token.getId() == null ? new JpaTokenUsuarioEntity()
                : em.find(JpaTokenUsuarioEntity.class, token.getId());
        if (entity == null) {
            throw new NoSuchElementException("Token ID=" + token.getId() + " nao encontrado");
        }
        entity.setClienteId(token.getClienteId());
        entity.setFinalidade(token.getFinalidade());
        entity.setTokenHash(token.getTokenHash());
        entity.setCriadoEm(token.getCriadoEm());
        entity.setExpiraEm(token.getExpiraEm());
        entity.setUsadoEm(token.getUsadoEm());
        if (entity.getId() == null) {
            em.persist(entity);
        }
        em.flush();
        return toEntity(entity);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<TokenUsuario> findByHashParaAtualizar(String tokenHash) {
        return em.createQuery("SELECT t FROM JpaTokenUsuarioEntity t WHERE t.tokenHash = :hash",
                        JpaTokenUsuarioEntity.class)
                .setParameter("hash", tokenHash)
                .setLockMode(LockModeType.PESSIMISTIC_WRITE)
                .getResultStream().findFirst().map(TokenUsuarioRepositoryImpl::toEntity);
    }

    @Override
    public List<TokenUsuario> findNaoUsados(Long clienteId, FinalidadeToken finalidade) {
        return em.createQuery("""
                        SELECT t FROM JpaTokenUsuarioEntity t
                        WHERE t.clienteId = :cliente AND t.finalidade = :finalidade AND t.usadoEm IS NULL
                        """, JpaTokenUsuarioEntity.class)
                .setParameter("cliente", clienteId)
                .setParameter("finalidade", finalidade)
                .getResultStream().map(TokenUsuarioRepositoryImpl::toEntity).toList();
    }

    @Override
    public Optional<TokenUsuario> findMaisRecente(Long clienteId, FinalidadeToken finalidade) {
        return em.createQuery("""
                        SELECT t FROM JpaTokenUsuarioEntity t
                        WHERE t.clienteId = :cliente AND t.finalidade = :finalidade
                        ORDER BY t.criadoEm DESC, t.id DESC
                        """, JpaTokenUsuarioEntity.class)
                .setParameter("cliente", clienteId)
                .setParameter("finalidade", finalidade)
                .setMaxResults(1)
                .getResultStream().findFirst().map(TokenUsuarioRepositoryImpl::toEntity);
    }

    private static TokenUsuario toEntity(JpaTokenUsuarioEntity e) {
        return new TokenUsuario(e.getId(), e.getClienteId(), e.getFinalidade(), e.getTokenHash(),
                e.getCriadoEm(), e.getExpiraEm(), e.getUsadoEm());
    }
}
