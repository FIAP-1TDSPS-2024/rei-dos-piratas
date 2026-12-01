package br.com.fiap.rei_dos_piratas.infrastructure.repository;

import br.com.fiap.rei_dos_piratas.domain.Enum.StatusDevolucaoEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.StatusEnum;
import br.com.fiap.rei_dos_piratas.infrastructure.entity.negocio.JpaDevolucaoEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface JpaDevolucaoEntityRepository extends JpaRepository<JpaDevolucaoEntity, Long> {

    org.springframework.data.domain.Page<JpaDevolucaoEntity> findAllByPedido_Id(Long pedidoId, Pageable pageable);

    org.springframework.data.domain.Page<JpaDevolucaoEntity> findAllByStatus(StatusDevolucaoEnum status, Pageable pageable);

    List<JpaDevolucaoEntity> findAllByPedido_Id(Long pedidoId);

    Optional<JpaDevolucaoEntity> findByPedidoFrete(UUID pedidoFrete);

    Optional<JpaDevolucaoEntity> findByNotaFiscal_IdDocumento(String idDocumento);

    @Query("SELECT d FROM JpaDevolucaoEntity d WHERE d.id IN :ids AND d.status = :status")
    List<JpaDevolucaoEntity> findByIdsAndStatus(@Param("ids") List<Long> ids, @Param("status") StatusDevolucaoEnum status);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE JpaDevolucaoEntity d SET d.status = :newStatus WHERE d.id IN :ids")
    void updateStatusBatch(@Param("ids") List<Long> ids, @Param("newStatus") StatusDevolucaoEnum newStatus);
}
