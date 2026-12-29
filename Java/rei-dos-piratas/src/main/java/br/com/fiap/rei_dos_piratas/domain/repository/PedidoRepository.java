package br.com.fiap.rei_dos_piratas.domain.repository;

import br.com.fiap.rei_dos_piratas.domain.entity.Cliente;
import br.com.fiap.rei_dos_piratas.domain.entity.Page;
import br.com.fiap.rei_dos_piratas.domain.entity.Pedido;
import br.com.fiap.rei_dos_piratas.domain.entity.Produto;
import br.com.fiap.rei_dos_piratas.domain.Enum.StatusEnum;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PedidoRepository {
    Page<Pedido> listAll(int pageNumber, int pageSize);
    Page<Pedido> listAllByClient(int pageNumber, int pageSize, Long clienteId);
    Page<Pedido> listAllByStatus(int pageNumber, int pageSize, StatusEnum status);
    Pedido findById(Long id);

    /** Pedidos do cliente que não foram cancelados (para as regras de cupom, ex.: primeiro pedido). */
    long contarPedidosNaoCancelados(Long clienteId);

    /**
     * Ids dos pedidos (qualquer forma de pagamento) aguardando pagamento cujo pagamento não tem cobrança e foi criado antes de
     * {@code limite} (a criação da cobrança ficou sem resposta do fornecedor). Em ordem de id.
     */
    List<Long> findSemCobrancaCriadosAntes(java.time.LocalDateTime limite);
    Pedido create(Pedido pedido);
    Pedido update(Pedido pedido);
    Optional<Pedido> findByPedidoFrete(UUID uuid);

    // Métodos de batch para otimização de performance
    List<Pedido> findByIdsAndStatus(List<Long> ids, StatusEnum status);
    void updateStatusBatch(List<Long> ids, StatusEnum newStatus);

    /** Pedidos cancelados cuja nota de venda continua autorizada (o cancelamento no emissor falhou). */
    List<Pedido> findCanceladosComNotaAutorizada();

    /** Pedido cuja nota de venda tem o id do documento no emissor; vazio se não houver. */
    Optional<Pedido> findByIdDocumentoNotaFiscal(String idDocumento);
}
