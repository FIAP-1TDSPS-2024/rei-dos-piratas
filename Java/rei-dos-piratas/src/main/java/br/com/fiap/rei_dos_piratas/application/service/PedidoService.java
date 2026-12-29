package br.com.fiap.rei_dos_piratas.application.service;

import br.com.fiap.rei_dos_piratas.domain.entity.DadosBoleto;
import br.com.fiap.rei_dos_piratas.domain.entity.Estorno;
import br.com.fiap.rei_dos_piratas.domain.entity.Page;
import br.com.fiap.rei_dos_piratas.domain.entity.PagamentoCartao;
import br.com.fiap.rei_dos_piratas.domain.entity.Pedido;
import br.com.fiap.rei_dos_piratas.domain.Enum.StatusEnum;
import br.com.fiap.rei_dos_piratas.domain.entity.EventoRastreio;
import br.com.fiap.rei_dos_piratas.domain.entity.EventoPagamento;
import br.com.fiap.rei_dos_piratas.domain.gateway.QrCodePix;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public interface PedidoService {
    Page<Pedido> findAll(int pageNumber, int pageSize);
    Page<Pedido> findAllByStatus(int pageNumber, int pageSize, StatusEnum status);
    Pedido findById(Long id);
    /** PIX ou boleto; cartão exige os dados do cartão e é recusado aqui. Não chame de dentro de uma transação. */
    Pedido fazerPedido(Pedido pedido);

    /**
     * Prévia do checkout: frete do serviço escolhido, desconto do cupom (se informado) e total, calculados como na
     * criação do pedido, sem gravar, sem baixar estoque e sem reservar o cupom.
     */
    Pedido simularPedido(Pedido pedido);
    /** {@code pagamentoCartao} é nulo para PIX/boleto e obrigatório para cartão. */
    Pedido fazerPedido(Pedido pedido, PagamentoCartao pagamentoCartao);
    String organizarPedidosParaEnvio(List<Long> pedidos);
    Map<Long, String> gerarEtiquetasParaEnvio(List<Long> pedidos);
    String imprimirEtiquetasEnvio(List<Long> pedidos);
    EfeitosRastreio rastreioPedidoWebhook(Pedido pedido, EventoRastreio evento);
    Optional<Pedido> findByPedidoFrete(UUID pedidoFrete);
    Pedido cancelarPedido(Long id);
    QrCodePix obterQrCodeCobrancaPix(Long id);
    /** Linha digitável, código de barras, URL e vencimento do boleto do pedido. */
    DadosBoleto obterBoleto(Long id);

    /** Estornos do pagamento do pedido (só o dono do pedido ou funcionário). */
    List<Estorno> listarEstornos(Long id);
    void processarEventoCobranca(Long pedidoId, EventoPagamento evento);

    /**
     * Resolve os pedidos (cartão, PIX ou boleto) que ficaram sem cobrança (a criação ficou sem resposta do fornecedor) e cujo
     * pagamento foi criado antes de {@code limite}: com cobrança no fornecedor, grava o id e o evento decide; sem
     * cobrança, cancela e devolve as reservas. Fornecedor sem resposta: o pedido fica para a próxima rodada.
     * Devolve quantos pedidos foram cancelados.
     */
    int expirarPedidosSemCobranca(java.time.LocalDateTime limite);
}
