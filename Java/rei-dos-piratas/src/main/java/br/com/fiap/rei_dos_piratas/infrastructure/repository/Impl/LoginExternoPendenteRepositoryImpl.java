package br.com.fiap.rei_dos_piratas.infrastructure.repository.Impl;

import br.com.fiap.rei_dos_piratas.domain.entity.IdentidadeExterna;
import br.com.fiap.rei_dos_piratas.domain.entity.LoginExternoPendente;
import br.com.fiap.rei_dos_piratas.domain.repository.LoginExternoPendenteRepository;
import br.com.fiap.rei_dos_piratas.infrastructure.entity.usuarios.JpaLoginExternoPendenteEntity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

@Repository
public class LoginExternoPendenteRepositoryImpl implements LoginExternoPendenteRepository {
    private final EntityManager em;

    public LoginExternoPendenteRepositoryImpl(EntityManager em) {
        this.em = em;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void salvar(LoginExternoPendente pendente) {
        IdentidadeExterna identidade = pendente.getIdentidade();
        em.createQuery("DELETE FROM JpaLoginExternoPendenteEntity p WHERE p.provedor = :provedor AND p.sujeito = :sujeito")
                .setParameter("provedor", identidade.provedor())
                .setParameter("sujeito", identidade.sujeito())
                .executeUpdate();
        JpaLoginExternoPendenteEntity entity = new JpaLoginExternoPendenteEntity();
        entity.setId(pendente.getId());
        entity.setEtapa(pendente.getEtapa());
        entity.setProvedor(identidade.provedor());
        entity.setSujeito(identidade.sujeito());
        entity.setEmail(identidade.email());
        entity.setEmailVerificado(identidade.emailVerificado());
        entity.setNome(identidade.nome());
        entity.setTokenHash(pendente.getTokenHash());
        entity.setCriadoEm(pendente.getCriadoEm());
        entity.setExpiraEm(pendente.getExpiraEm());
        em.persist(entity);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<LoginExternoPendente> findByTokenHashParaAtualizar(String tokenHash) {
        return em.createQuery("SELECT p FROM JpaLoginExternoPendenteEntity p WHERE p.tokenHash = :hash",
                        JpaLoginExternoPendenteEntity.class)
                .setParameter("hash", tokenHash)
                .setLockMode(LockModeType.PESSIMISTIC_WRITE)
                .getResultStream().findFirst()
                .map(LoginExternoPendenteRepositoryImpl::toDomain);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void remover(UUID id) {
        em.createQuery("DELETE FROM JpaLoginExternoPendenteEntity p WHERE p.id = :id")
                .setParameter("id", id).executeUpdate();
    }

    private static LoginExternoPendente toDomain(JpaLoginExternoPendenteEntity entity) {
        var identidade = new IdentidadeExterna(entity.getProvedor(), entity.getSujeito(), entity.getEmail(),
                entity.isEmailVerificado(), entity.getNome());
        return new LoginExternoPendente(entity.getId(), entity.getEtapa(), identidade, entity.getTokenHash(),
                entity.getCriadoEm(), entity.getExpiraEm());
    }
}
