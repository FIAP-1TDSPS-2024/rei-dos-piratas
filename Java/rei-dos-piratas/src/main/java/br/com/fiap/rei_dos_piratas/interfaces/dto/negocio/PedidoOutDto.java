package br.com.fiap.rei_dos_piratas.interfaces.dto.negocio;

import br.com.fiap.rei_dos_piratas.domain.Enum.StatusEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.TipoPagamentoEnum;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record PedidoOutDto(
        Long id,

        @PastOrPresent(message = "A data de criação do pedido deve estar no presente ou passado")
        @NotNull(message = "A data de criação do pedido não pode ser nula")
        LocalDate dataPedido,

        @PastOrPresent(message = "A data de entrega do pedido deve estar no presente ou passado")
        LocalDate dataEntrega,

        LocalDate previsaoEntrega,

        @PastOrPresent(message = "A data de cancelamento do pedido deve estar no presente ou passado")
        LocalDate dataCancelamento,

        @Digits(fraction = 2, integer = 6, message = "O preço total do pedido deve ter até 8 digitos com 2 dígitos após a vírgula")
        @DecimalMin(value = "0.0", inclusive = false, message = "O preço total não pode ser negativo")
        BigDecimal valorTotal,

        @Digits(fraction = 2, integer = 6, message = "O valor do frete do pedido deve ter até 8 digitos com 2 dígitos após a vírgula")
        @DecimalMin(value = "0.0", inclusive = false, message = "O valor do frete não pode ser negativo")
        BigDecimal valorFrete,

        @NotNull(message = "O status do pedido não pode ser nulo")
        StatusEnum status,

        @NotNull(message = "Os produtos adicionados do pedido não pode ser nulo")
        List<ItemProdutoOutDto> produtosAdicionados,

        // Dados do cliente e entrega
        String nomeCliente,
        // Endereço de entrega formatado (ex: "Rua X, 10, Centro, 01310-100 - Brasil")
        String enderecoEntrega,

        // Dados de rastreio e envio (Melhor Envio)
        String notaFiscal,
        UUID pedidoFrete,
        String protocoloEnvio,
        // Status de entrega conforme retornado pelo webhook do Melhor Envio
        String statusEnvio,
        // Código de rastreio
        String tracking,
        // URL de rastreio
        String trackingUrl,
        TipoPagamentoEnum tipoPagamento,
        BigDecimal valorLiquido,
        String idCobranca,
        // PDF do boleto (só pagamento por boleto)
        String urlBoleto,
        // Status do pagamento (PENDENTE, CONFIRMADO, RECEBIDO, RECUSADO, CANCELADO, ESTORNADO)
        br.com.fiap.rei_dos_piratas.domain.Enum.StatusPagamentoEnum statusPagamento,
        // Cupom usado no pedido (nulo sem cupom) e os descontos; valor_total já é líquido e valor_frete é o cheio
        String codigoCupom,
        BigDecimal descontoItens,
        BigDecimal descontoFrete
) {
    public PedidoOutDto(Long id, LocalDate dataPedido, LocalDate dataEntrega, LocalDate previsaoEntrega,
                        LocalDate dataCancelamento, BigDecimal valorTotal, BigDecimal valorFrete, StatusEnum status,
                        List<ItemProdutoOutDto> produtosAdicionados, String nomeCliente, String enderecoEntrega,
                        String notaFiscal, UUID pedidoFrete, String protocoloEnvio, String statusEnvio,
                        String tracking, String trackingUrl, TipoPagamentoEnum tipoPagamento, BigDecimal valorLiquido,
                        String idCobranca, String urlBoleto,
                        br.com.fiap.rei_dos_piratas.domain.Enum.StatusPagamentoEnum statusPagamento) {
        this(id, dataPedido, dataEntrega, previsaoEntrega, dataCancelamento, valorTotal, valorFrete, status,
                produtosAdicionados, nomeCliente, enderecoEntrega, notaFiscal, pedidoFrete, protocoloEnvio,
                statusEnvio, tracking, trackingUrl, tipoPagamento, valorLiquido, idCobranca, urlBoleto, statusPagamento,
                null, BigDecimal.ZERO, BigDecimal.ZERO);
    }

    /** Desconto do cupom nos itens mais o do frete; zero sem cupom. */
    public BigDecimal descontoTotal() {
        BigDecimal itens = descontoItens == null ? BigDecimal.ZERO : descontoItens;
        return descontoFrete == null ? itens : itens.add(descontoFrete);
    }

    /** Frete efetivamente cobrado (frete menos o desconto do cupom de frete). */
    public BigDecimal freteCobrado() {
        if (valorFrete == null) {
            return null;
        }
        return descontoFrete == null ? valorFrete : valorFrete.subtract(descontoFrete);
    }

    public PedidoOutDto(Long id, LocalDate dataPedido, LocalDate dataEntrega, LocalDate previsaoEntrega,
                        LocalDate dataCancelamento, BigDecimal valorTotal, BigDecimal valorFrete, StatusEnum status,
                        List<ItemProdutoOutDto> produtosAdicionados, String nomeCliente, String enderecoEntrega,
                        String notaFiscal, UUID pedidoFrete, String protocoloEnvio, String statusEnvio,
                        String tracking, String trackingUrl, TipoPagamentoEnum tipoPagamento, BigDecimal valorLiquido,
                        String idCobranca, String urlBoleto) {
        this(id, dataPedido, dataEntrega, previsaoEntrega, dataCancelamento, valorTotal, valorFrete, status,
                produtosAdicionados, nomeCliente, enderecoEntrega, notaFiscal, pedidoFrete, protocoloEnvio,
                statusEnvio, tracking, trackingUrl, tipoPagamento, valorLiquido, idCobranca, urlBoleto, null);
    }

    public PedidoOutDto(Long id, LocalDate dataPedido, LocalDate dataEntrega, LocalDate previsaoEntrega,
                        LocalDate dataCancelamento, BigDecimal valorTotal, BigDecimal valorFrete, StatusEnum status,
                        List<ItemProdutoOutDto> produtosAdicionados, String nomeCliente, String enderecoEntrega,
                        String notaFiscal, UUID pedidoFrete, String protocoloEnvio, String statusEnvio,
                        String tracking, String trackingUrl) {
        this(id, dataPedido, dataEntrega, previsaoEntrega, dataCancelamento, valorTotal, valorFrete, status,
                produtosAdicionados, nomeCliente, enderecoEntrega, notaFiscal, pedidoFrete, protocoloEnvio,
                statusEnvio, tracking, trackingUrl, null, null, null, null, null);
    }
}
