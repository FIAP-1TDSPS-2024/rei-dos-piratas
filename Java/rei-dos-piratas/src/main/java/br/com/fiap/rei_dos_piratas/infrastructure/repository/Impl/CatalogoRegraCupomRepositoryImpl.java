package br.com.fiap.rei_dos_piratas.infrastructure.repository.Impl;

import br.com.fiap.rei_dos_piratas.domain.entity.Genero;
import br.com.fiap.rei_dos_piratas.infrastructure.entity.negocio.JpaGeneroEntity;
import br.com.fiap.rei_dos_piratas.infrastructure.mapper.jpa.negocio.JpaGeneroMapper;
import br.com.fiap.rei_dos_piratas.domain.entity.cupom.CampoRegraCupom;
import br.com.fiap.rei_dos_piratas.domain.entity.cupom.CatalogoRegrasCupom;
import br.com.fiap.rei_dos_piratas.domain.entity.cupom.OperadorRegraCupom;
import br.com.fiap.rei_dos_piratas.domain.repository.CatalogoRegraCupomRepository;
import br.com.fiap.rei_dos_piratas.infrastructure.entity.cupom.JpaCampoRegraCupomEntity;
import br.com.fiap.rei_dos_piratas.infrastructure.entity.cupom.JpaOperadorRegraCupomEntity;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Repository
@Transactional(readOnly = true)
public class CatalogoRegraCupomRepositoryImpl implements CatalogoRegraCupomRepository {
    private final EntityManager em;

    public CatalogoRegraCupomRepositoryImpl(EntityManager em) {
        this.em = em;
    }

    @Override
    public CatalogoRegrasCupom carregar() {
        List<CatalogoRegrasCupom.Campo> campos = em.createQuery(
                        "SELECT c FROM JpaCampoRegraCupomEntity c ORDER BY c.id", JpaCampoRegraCupomEntity.class)
                .getResultStream()
                .map(c -> new CatalogoRegrasCupom.Campo(CampoRegraCupom.valueOf(c.getCodigo()), c.getRotulo()))
                .toList();
        List<CatalogoRegrasCupom.Operador> operadores = em.createQuery(
                        "SELECT o FROM JpaOperadorRegraCupomEntity o ORDER BY o.id", JpaOperadorRegraCupomEntity.class)
                .getResultStream()
                .map(o -> new CatalogoRegrasCupom.Operador(OperadorRegraCupom.valueOf(o.getCodigo()), o.getRotulo()))
                .toList();
        List<Genero> generos = em.createQuery("SELECT g FROM JpaGeneroEntity g ORDER BY g.codigo", JpaGeneroEntity.class)
                .getResultStream().map(JpaGeneroMapper::toEntity).toList();
        return new CatalogoRegrasCupom(campos, operadores, generos);
    }
}
