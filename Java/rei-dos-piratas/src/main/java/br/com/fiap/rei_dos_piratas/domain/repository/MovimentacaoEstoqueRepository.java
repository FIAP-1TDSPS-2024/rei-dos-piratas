package br.com.fiap.rei_dos_piratas.domain.repository;

import br.com.fiap.rei_dos_piratas.domain.entity.AjusteEstoque;
import br.com.fiap.rei_dos_piratas.domain.entity.MovimentacaoEstoque;

import java.util.Collection;
import java.util.List;

/** Histórico do estoque: só recebe linhas novas. */
public interface MovimentacaoEstoqueRepository {
    /** Exige a transação que mudou o estoque: ou os dois são gravados, ou nenhum. */
    void registrar(MovimentacaoEstoque movimentacao);

    /** O ajuste manual mais recente de cada produto; produto nunca ajustado não aparece. */
    List<AjusteEstoque> ultimosAjustes(Collection<Long> produtoIds);
}
