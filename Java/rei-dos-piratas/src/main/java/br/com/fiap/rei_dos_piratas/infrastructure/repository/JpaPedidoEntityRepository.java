package br.com.fiap.rei_dos_piratas.infrastructure.repository;

import br.com.fiap.rei_dos_piratas.domain.Enum.StatusEnum;
import br.com.fiap.rei_dos_piratas.infrastructure.entity.negocio.JpaPedidoEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface JpaPedidoEntityRepository extends JpaRepository<JpaPedidoEntity, Long> {

    Page<JpaPedidoEntity> findAllByCliente_Id(Long clienteId, Pageable pageable);

    Page<JpaPedidoEntity> findAllByStatus(StatusEnum status, Pageable pageable);

    Optional<JpaPedidoEntity> findByPedidoFrete(UUID pedidoFrete);

    // Batch operations for performance optimization
    Optional<JpaPedidoEntity> findByNotaFiscal_IdDocumento(String idDocumento);

    @Query("SELECT p FROM JpaPedidoEntity p JOIN p.notaFiscal n WHERE p.status = :statusPedido AND n.status = :statusNota ORDER BY p.id")
    List<JpaPedidoEntity> findByStatusAndNotaFiscalStatus(@Param("statusPedido") StatusEnum statusPedido,
            @Param("statusNota") br.com.fiap.rei_dos_piratas.domain.Enum.StatusNotaFiscalEnum statusNota);

    @Query("SELECT p FROM JpaPedidoEntity p WHERE p.id IN :ids AND p.status = :status")
    List<JpaPedidoEntity> findByIdsAndStatus(@Param("ids") List<Long> ids, @Param("status") StatusEnum status);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE JpaPedidoEntity p SET p.status = :newStatus WHERE p.id IN :ids")
    void updateStatusBatch(@Param("ids") List<Long> ids, @Param("newStatus") StatusEnum newStatus);

    @Query("SELECT pg.pedido.id FROM JpaPagamentoEntity pg WHERE pg.tipo = :tipo AND pg.idCobranca IS NULL "
            + "AND pg.dataCriacao < :limite AND pg.pedido.status = :status ORDER BY pg.pedido.id")
    List<Long> findIdsSemCobranca(@Param("tipo") br.com.fiap.rei_dos_piratas.domain.Enum.TipoPagamentoEnum tipo,
            @Param("status") StatusEnum status, @Param("limite") java.time.LocalDateTime limite);

    long countByCliente_IdAndStatusNot(Long clienteId, br.com.fiap.rei_dos_piratas.domain.Enum.StatusEnum status);
}
