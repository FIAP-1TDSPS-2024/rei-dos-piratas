package br.com.fiap.rei_dos_piratas.infrastructure.repository.Impl;

import br.com.fiap.rei_dos_piratas.domain.Enum.OrigemMovimentacaoEstoqueEnum;
import br.com.fiap.rei_dos_piratas.domain.entity.AjusteEstoque;
import br.com.fiap.rei_dos_piratas.domain.entity.MovimentacaoEstoque;
import br.com.fiap.rei_dos_piratas.domain.repository.MovimentacaoEstoqueRepository;
import br.com.fiap.rei_dos_piratas.infrastructure.entity.negocio.JpaMovimentacaoEstoqueEntity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Tuple;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;

@Transactional(readOnly = true)
public class MovimentacaoEstoqueRepositoryImpl implements MovimentacaoEstoqueRepository {
    private final EntityManager em;

    public MovimentacaoEstoqueRepositoryImpl(EntityManager em) {
        this.em = em;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void registrar(MovimentacaoEstoque movimentacao) {
        em.persist(new JpaMovimentacaoEstoqueEntity(null, movimentacao.produtoId(), movimentacao.quantidade(),
                movimentacao.estoqueResultante(), movimentacao.origem(), movimentacao.funcionarioId(),
                movimentacao.pedidoId(), movimentacao.devolucaoId(), movimentacao.data()));
        em.flush();
    }

    @Override
    public List<AjusteEstoque> ultimosAjustes(Collection<Long> produtoIds) {
        if (produtoIds.isEmpty()) {
            return List.of();
        }
        return em.createQuery("""
                        SELECT m, f.nomeCompleto FROM JpaMovimentacaoEstoqueEntity m
                        JOIN JpaFuncionarioEntity f ON f.id = m.funcionarioId
                        WHERE m.id IN (SELECT MAX(u.id) FROM JpaMovimentacaoEstoqueEntity u
                                       WHERE u.produtoId IN :produtos AND u.origem = :manual GROUP BY u.produtoId)
                        """, Tuple.class)
                .setParameter("produtos", produtoIds)
                .setParameter("manual", OrigemMovimentacaoEstoqueEnum.AJUSTE_MANUAL)
                .getResultStream().map(linha -> {
                    JpaMovimentacaoEstoqueEntity ajuste = linha.get(0, JpaMovimentacaoEstoqueEntity.class);
                    return new AjusteEstoque(ajuste.getProdutoId(), ajuste.getEstoqueResultante() - ajuste.getQuantidade(),
                            ajuste.getEstoqueResultante(), linha.get(1, String.class), ajuste.getCriadoEm());
                }).toList();
    }
}
