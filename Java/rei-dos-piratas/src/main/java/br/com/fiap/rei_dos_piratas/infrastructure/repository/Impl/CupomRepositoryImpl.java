package br.com.fiap.rei_dos_piratas.infrastructure.repository.Impl;

import br.com.fiap.rei_dos_piratas.domain.entity.Page;
import br.com.fiap.rei_dos_piratas.domain.entity.cupom.Cupom;
import br.com.fiap.rei_dos_piratas.domain.entity.cupom.GrupoRegraCupom;
import br.com.fiap.rei_dos_piratas.domain.entity.cupom.RegraCupom;
import br.com.fiap.rei_dos_piratas.domain.exceptions.UniqueKeyDuplicatedException;
import br.com.fiap.rei_dos_piratas.domain.repository.CupomRepository;
import br.com.fiap.rei_dos_piratas.infrastructure.entity.cupom.JpaCampoRegraCupomEntity;
import br.com.fiap.rei_dos_piratas.infrastructure.entity.cupom.JpaCupomEntity;
import br.com.fiap.rei_dos_piratas.infrastructure.entity.cupom.JpaGrupoRegraCupomEntity;
import br.com.fiap.rei_dos_piratas.infrastructure.entity.cupom.JpaOperadorRegraCupomEntity;
import br.com.fiap.rei_dos_piratas.infrastructure.entity.cupom.JpaRegraCupomEntity;
import br.com.fiap.rei_dos_piratas.infrastructure.mapper.jpa.cupom.JpaCupomMapper;
import jakarta.persistence.EntityManager;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Repository
@Transactional(readOnly = true)
public class CupomRepositoryImpl implements CupomRepository {
    private final EntityManager em;

    public CupomRepositoryImpl(EntityManager em) {
        this.em = em;
    }

    @Override
    @Transactional
    public Cupom salvar(Cupom cupom) {
        exigirCodigoLivre(cupom);
        JpaCupomEntity entity;
        if (cupom.getId() == null) {
            entity = new JpaCupomEntity();
            entity.setUsos(cupom.getUsos());
            entity.setFuncionarioId(cupom.getFuncionarioId());
            entity.setCriadoEm(cupom.getCriadoEm());
        } else {
            entity = em.find(JpaCupomEntity.class, cupom.getId());
            if (entity == null) {
                throw new NoSuchElementException("Cupom ID=" + cupom.getId() + " nao encontrado");
            }
            // Apaga os grupos antigos antes de inserir os novos (a ordem é única por cupom)
            entity.getGrupos().clear();
            em.flush();
        }
        entity.setCodigo(cupom.getCodigo());
        entity.setDescricao(cupom.getDescricao());
        entity.setAlvo(cupom.getAlvo());
        entity.setTipoDesconto(cupom.getTipoDesconto());
        entity.setValor(cupom.getValor());
        entity.setValorMaximoDesconto(cupom.getValorMaximoDesconto());
        entity.setValidoDe(cupom.getValidoDe());
        entity.setValidoAte(cupom.getValidoAte());
        entity.setLimiteUsos(cupom.getLimiteUsos());
        entity.setLimiteUsosPorCliente(cupom.getLimiteUsosPorCliente());
        entity.setAtivo(cupom.isAtivo());
        adicionarGrupos(entity, cupom);
        if (entity.getId() == null) {
            em.persist(entity);
        }
        em.flush();
        log.info("[REPO-CUPOM] Cupom ID={} gravado com {} grupo(s)", entity.getId(), entity.getGrupos().size());
        return JpaCupomMapper.toEntity(entity);
    }

    private void exigirCodigoLivre(Cupom cupom) {
        boolean emUso = em.createQuery("SELECT c.id FROM JpaCupomEntity c WHERE c.codigo = :codigo", Long.class)
                .setParameter("codigo", cupom.getCodigo())
                .getResultStream().anyMatch(id -> !id.equals(cupom.getId()));
        if (emUso) {
            throw new UniqueKeyDuplicatedException("Já existe um cupom com esse código.");
        }
    }

    private void adicionarGrupos(JpaCupomEntity entity, Cupom cupom) {
        Map<String, JpaCampoRegraCupomEntity> campos = catalogo(JpaCampoRegraCupomEntity.class,
                JpaCampoRegraCupomEntity::getCodigo);
        Map<String, JpaOperadorRegraCupomEntity> operadores = catalogo(JpaOperadorRegraCupomEntity.class,
                JpaOperadorRegraCupomEntity::getCodigo);
        for (GrupoRegraCupom grupo : cupom.getGrupos()) {
            JpaGrupoRegraCupomEntity grupoJpa = new JpaGrupoRegraCupomEntity();
            grupoJpa.setCupom(entity);
            grupoJpa.setOrdem(grupo.getOrdem());
            for (RegraCupom regra : grupo.getRegras()) {
                JpaRegraCupomEntity regraJpa = new JpaRegraCupomEntity();
                regraJpa.setGrupo(grupoJpa);
                regraJpa.setCampo(doCatalogo(campos, regra.getCampo().name()));
                regraJpa.setOperador(doCatalogo(operadores, regra.getOperador().name()));
                regraJpa.setValor(regra.getValor());
                grupoJpa.getRegras().add(regraJpa);
            }
            entity.getGrupos().add(grupoJpa);
        }
    }

    private <T> Map<String, T> catalogo(Class<T> tipo, Function<T, String> codigo) {
        return em.createQuery("SELECT c FROM " + tipo.getSimpleName() + " c", tipo).getResultStream()
                .collect(Collectors.toMap(codigo, Function.identity()));
    }

    private static <T> T doCatalogo(Map<String, T> catalogo, String codigo) {
        T item = catalogo.get(codigo);
        if (item == null) {
            throw new IllegalStateException("Codigo " + codigo + " ausente do catalogo de regras de cupom");
        }
        return item;
    }

    @Override
    public Cupom findById(Long id) {
        JpaCupomEntity entity = em.find(JpaCupomEntity.class, id);
        if (entity == null) {
            throw new NoSuchElementException("Cupom ID=" + id + " nao encontrado");
        }
        return JpaCupomMapper.toEntity(entity);
    }

    @Override
    public Page<Cupom> listar(int pageNumber, int pageSize) {
        long total = em.createQuery("SELECT COUNT(c) FROM JpaCupomEntity c", Long.class).getSingleResult();
        List<Cupom> itens = em.createQuery("SELECT c FROM JpaCupomEntity c ORDER BY c.criadoEm DESC, c.id DESC",
                        JpaCupomEntity.class)
                .setFirstResult(pageNumber * pageSize)
                .setMaxResults(pageSize)
                .getResultStream().map(JpaCupomMapper::toEntity).toList();
        int paginas = (int) ((total + pageSize - 1) / pageSize);
        return new Page<>(paginas, pageNumber, itens, total);
    }

    @Override
    public Optional<Cupom> findByCodigo(String codigo) {
        return em.createQuery("SELECT c FROM JpaCupomEntity c WHERE c.codigo = :codigo", JpaCupomEntity.class)
                .setParameter("codigo", Cupom.normalizarCodigo(codigo))
                .getResultStream().findFirst().map(JpaCupomMapper::toEntity);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean reservarUso(Long cupomId) {
        int alteradas = em.createNativeQuery("""
                        UPDATE CUPONS SET usos = usos + 1
                        WHERE id = :id AND (limite_usos IS NULL OR usos < limite_usos)
                        """)
                .setParameter("id", cupomId)
                .executeUpdate();
        return alteradas == 1;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void liberarUso(Long cupomId) {
        em.createNativeQuery("UPDATE CUPONS SET usos = usos - 1 WHERE id = :id AND usos > 0")
                .setParameter("id", cupomId)
                .executeUpdate();
    }
}
