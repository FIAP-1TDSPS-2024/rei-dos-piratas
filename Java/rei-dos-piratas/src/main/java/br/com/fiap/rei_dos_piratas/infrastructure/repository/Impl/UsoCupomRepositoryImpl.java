package br.com.fiap.rei_dos_piratas.infrastructure.repository.Impl;

import br.com.fiap.rei_dos_piratas.domain.entity.cupom.UsoCupom;
import br.com.fiap.rei_dos_piratas.domain.repository.UsoCupomRepository;
import br.com.fiap.rei_dos_piratas.infrastructure.entity.cupom.JpaUsoCupomEntity;
import br.com.fiap.rei_dos_piratas.infrastructure.mapper.jpa.cupom.JpaCupomMapper;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.NoSuchElementException;
import java.util.Optional;

@Repository
@Transactional(readOnly = true)
public class UsoCupomRepositoryImpl implements UsoCupomRepository {
    private final EntityManager em;

    public UsoCupomRepositoryImpl(EntityManager em) {
        this.em = em;
    }

    @Override
    @Transactional
    public UsoCupom salvar(UsoCupom uso) {
        JpaUsoCupomEntity entity;
        if (uso.getId() == null) {
            entity = new JpaUsoCupomEntity();
            entity.setCupomId(uso.getCupomId());
            entity.setPedidoId(uso.getPedidoId());
            entity.setClienteId(uso.getClienteId());
            entity.setValorDesconto(uso.getValorDesconto());
            entity.setUsadoEm(uso.getUsadoEm());
        } else {
            entity = em.find(JpaUsoCupomEntity.class, uso.getId());
            if (entity == null) {
                throw new NoSuchElementException("Uso de cupom ID=" + uso.getId() + " nao encontrado");
            }
        }
        entity.setLiberadoEm(uso.getLiberadoEm());
        if (entity.getId() == null) {
            em.persist(entity);
        }
        em.flush();
        return JpaCupomMapper.toUso(entity);
    }

    @Override
    public Optional<UsoCupom> findByPedidoId(Long pedidoId) {
        return em.createQuery("SELECT u FROM JpaUsoCupomEntity u WHERE u.pedidoId = :pedido", JpaUsoCupomEntity.class)
                .setParameter("pedido", pedidoId)
                .getResultStream().findFirst().map(JpaCupomMapper::toUso);
    }

    @Override
    public long contarUsosAtivos(Long cupomId, Long clienteId) {
        return em.createQuery("""
                        SELECT COUNT(u) FROM JpaUsoCupomEntity u
                        WHERE u.cupomId = :cupom AND u.clienteId = :cliente AND u.liberadoEm IS NULL
                        """, Long.class)
                .setParameter("cupom", cupomId)
                .setParameter("cliente", clienteId)
                .getSingleResult();
    }
}
