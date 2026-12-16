package br.com.fiap.rei_dos_piratas.domain.repository;

import br.com.fiap.rei_dos_piratas.domain.entity.Page;
import br.com.fiap.rei_dos_piratas.domain.entity.cupom.Cupom;

import java.util.Optional;

/** Cupons com seus grupos e condições (agregado). */
public interface CupomRepository {
    /**
     * Grava um cupom novo ou a edição de um existente (os grupos e condições são substituídos). Não altera o
     * contador de usos de um cupom existente: ele só muda por {@link #reservarUso} e {@link #liberarUso}.
     */
    Cupom salvar(Cupom cupom);

    /** @throws java.util.NoSuchElementException se o id não existe */
    Cupom findById(Long id);

    /** Do mais recente para o mais antigo. */
    Page<Cupom> listar(int pageNumber, int pageSize);

    /** Procura pelo código já normalizado ({@link Cupom#normalizarCodigo}). */
    Optional<Cupom> findByCodigo(String codigo);

    /**
     * Soma um uso se o cupom ainda não atingiu o limite, numa única instrução (sem corrida entre dois pedidos).
     * Devolve {@code false} se o cupom esgotou. Exige transação.
     */
    boolean reservarUso(Long cupomId);

    /** Devolve um uso ao cupom (pedido cancelado). Nunca deixa o contador negativo. Exige transação. */
    void liberarUso(Long cupomId);
}
