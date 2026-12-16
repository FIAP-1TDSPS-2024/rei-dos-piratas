package br.com.fiap.rei_dos_piratas.domain.entity;

import br.com.fiap.rei_dos_piratas.domain.Enum.StatusEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.TipoPagamentoEnum;
import br.com.fiap.rei_dos_piratas.domain.entity.cupom.AplicacaoCupom;
import br.com.fiap.rei_dos_piratas.domain.entity.fiscal.NotaFiscal;
import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import jakarta.validation.constraints.*;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Data
@NoArgsConstructor
public class Pedido {
    private Long id;

    @PastOrPresent(message = "A data de criação do pedido deve estar no presente ou passado")
    @NotNull(message = "A data de criação do pedido não pode ser nula")
    private LocalDate dataPedido;

    @PastOrPresent(message = "A data de entrega do pedido deve estar no presente ou passado")
    private LocalDate dataEntrega;

    private LocalDate dataPrevisaoEntrega;

    @PastOrPresent(message = "A data de cancelamento do pedido deve estar no presente ou passado")
    private LocalDate dataCancelamento;

    @Digits(fraction = 2, integer = 6, message = "O preço total do pedido deve ter até 8 digitos com 2 dígitos após a vírgula")
    @DecimalMin(value = "0.0", inclusive = false, message = "O preço total não pode ser negativo")
    private BigDecimal valorTotal;

    @Digits(fraction = 2, integer = 6, message = "O preço do frete do pedido deve ter até 8 digitos com 2 dígitos após a vírgula")
    @DecimalMin(value = "0.0", inclusive = false, message = "O preço do frete do pedido não pode ser negativo")
    private BigDecimal valorFrete;

    @NotNull(message = "O status do pedido não pode ser nulo")
    private StatusEnum status;

    @NotNull(message = "O pedido deve ter um cliente associado")
    private Cliente cliente;

    @Size(min = 1, message = "O pedido deve ter pelo menos um produto")
    @jakarta.validation.Valid
    private List<ItemProdutoPedido> produtosAdicionados;

    @NotNull(message = "O pedido deve possuir um endereço para entrega")
    private Endereco enderecoEntrega;

    @NotNull(message = "O pedido deve definir um serviço para entrega")
    private Long servicoEntrega;

    /** Nota fiscal de venda do pedido (a de devolução fica na Devolucao). */
    @jakarta.validation.Valid
    private NotaFiscal notaFiscal;

    private UUID pedidoFrete;

    private String protocoloEnvio;

    private String statusEnvio;

    private String tracking;

    private String trackingUrl;

    /** Pagamento do pedido (um por pedido). */
    @jakarta.validation.Valid
    private Pagamento pagamento;

    /** Cupom usado (outro agregado: só o id e o código para exibição); nulo sem cupom. */
    private Long cupomId;

    private String codigoCupom;

    /** Soma dos descontos dos itens ({@link ItemProdutoPedido#getValorDesconto}). */
    @NotNull
    @DecimalMin(value = "0.0", message = "O desconto dos itens não pode ser negativo")
    private BigDecimal descontoItens = BigDecimal.ZERO;

    /** Desconto sobre o frete; o {@link #valorFrete} continua sendo o frete cheio. */
    @NotNull
    @DecimalMin(value = "0.0", message = "O desconto do frete não pode ser negativo")
    private BigDecimal descontoFrete = BigDecimal.ZERO;

    public Pedido(Long id, LocalDate dataPedido, LocalDate dataEntrega, LocalDate dataPrevisaoEntrega,
                  LocalDate dataCancelamento, BigDecimal valorTotal, BigDecimal valorFrete, StatusEnum status,
                  Cliente cliente, List<ItemProdutoPedido> produtosAdicionados, Endereco enderecoEntrega,
                  Long servicoEntrega, NotaFiscal notaFiscal, UUID pedidoFrete, String protocoloEnvio,
                  String statusEnvio, String tracking, String trackingUrl, Pagamento pagamento) {
        this.id = id;
        this.dataPedido = dataPedido;
        this.dataEntrega = dataEntrega;
        this.dataPrevisaoEntrega = dataPrevisaoEntrega;
        this.dataCancelamento = dataCancelamento;
        this.valorTotal = valorTotal;
        this.valorFrete = valorFrete;
        this.status = status;
        this.cliente = cliente;
        this.produtosAdicionados = produtosAdicionados;
        this.enderecoEntrega = enderecoEntrega;
        this.servicoEntrega = servicoEntrega;
        this.notaFiscal = notaFiscal;
        this.pedidoFrete = pedidoFrete;
        this.protocoloEnvio = protocoloEnvio;
        this.statusEnvio = statusEnvio;
        this.tracking = tracking;
        this.trackingUrl = trackingUrl;
        this.pagamento = pagamento;
    }

    public Pedido(Long id, LocalDate dataPedido, LocalDate dataEntrega, LocalDate dataPrevisaoEntrega,
                  LocalDate dataCancelamento, BigDecimal valorTotal, BigDecimal valorFrete, StatusEnum status,
                  Cliente cliente, List<ItemProdutoPedido> produtosAdicionados, Endereco enderecoEntrega,
                  Long servicoEntrega, NotaFiscal notaFiscal, UUID pedidoFrete, String protocoloEnvio,
                  String statusEnvio, String tracking, String trackingUrl) {
        this(id, dataPedido, dataEntrega, dataPrevisaoEntrega, dataCancelamento, valorTotal, valorFrete, status,
                cliente, produtosAdicionados, enderecoEntrega, servicoEntrega, notaFiscal, pedidoFrete,
                protocoloEnvio, statusEnvio, tracking, trackingUrl, null);
    }

    public Pedido(Cliente cliente, Endereco enderecoEntrega, List<ItemProdutoPedido> produtosAdicionados, Long servicoEntrega) {
        this(cliente, enderecoEntrega, produtosAdicionados, servicoEntrega, null);
    }

    public Pedido(Cliente cliente, Endereco enderecoEntrega, List<ItemProdutoPedido> produtosAdicionados, Long servicoEntrega, TipoPagamentoEnum tipoPagamento) {
        this.dataPedido = LocalDate.now();
        this.status = StatusEnum.AGUARDANDO_PAGAMENTO;
        this.cliente = cliente;
        this.enderecoEntrega = enderecoEntrega;
        this.produtosAdicionados = produtosAdicionados;
        this.servicoEntrega = servicoEntrega;
        this.pagamento = tipoPagamento == null ? null : Pagamento.pendente(tipoPagamento);
    }

    /** Registra o desconto do cupom: um valor por item, na ordem dos itens, e o desconto do frete. */
    public void aplicarCupom(Long cupomId, String codigoCupom, AplicacaoCupom aplicacao) {
        List<BigDecimal> porItem = aplicacao.descontoPorItem();
        if (produtosAdicionados == null || porItem.size() != produtosAdicionados.size()) {
            throw new RegraDeNegocioException("O desconto do cupom não corresponde aos itens do pedido.");
        }
        for (int i = 0; i < porItem.size(); i++) {
            produtosAdicionados.get(i).setValorDesconto(porItem.get(i));
        }
        this.cupomId = cupomId;
        this.codigoCupom = codigoCupom;
        this.descontoItens = aplicacao.descontoItens();
        this.descontoFrete = aplicacao.descontoFrete();
    }

    /** Itens menos os descontos, mais o frete cobrado. */
    public BigDecimal calcularValorTotal() {
        if (valorFrete == null) {
            throw new RegraDeNegocioException("Consulte o valor do frete do pedido antes do cálculo de valor total");
        }
        return produtosAdicionados.stream()
                .map(ItemProdutoPedido::valorPago)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .add(freteCobrado());
    }

    /** Frete pago pelo cliente (frete cheio menos o desconto do frete). */
    public BigDecimal freteCobrado() {
        return valorFrete == null ? null : valorFrete.subtract(descontoFrete == null ? BigDecimal.ZERO : descontoFrete);
    }

    /** Tipo de pagamento escolhido no pedido (vem do pagamento). */
    public TipoPagamentoEnum getTipoPagamento() {
        return this.pagamento == null ? null : this.pagamento.getTipo();
    }
}