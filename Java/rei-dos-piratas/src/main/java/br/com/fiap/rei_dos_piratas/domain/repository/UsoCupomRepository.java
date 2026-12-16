package br.com.fiap.rei_dos_piratas.domain.repository;

import br.com.fiap.rei_dos_piratas.domain.entity.cupom.UsoCupom;

import java.util.Optional;

/** Histórico de uso dos cupons (um por pedido). */
public interface UsoCupomRepository {
    /** Grava um uso novo ou a liberação de um existente. */
    UsoCupom salvar(UsoCupom uso);

    Optional<UsoCupom> findByPedidoId(Long pedidoId);

    /** Usos do cupom pelo cliente que não foram liberados (para o limite por cliente). */
    long contarUsosAtivos(Long cupomId, Long clienteId);
}
