package br.com.fiap.rei_dos_piratas.interfaces.mapper.negocio;

import br.com.fiap.rei_dos_piratas.domain.Enum.TipoPagamentoEnum;
import br.com.fiap.rei_dos_piratas.domain.entity.Cliente;
import br.com.fiap.rei_dos_piratas.domain.entity.Endereco;
import br.com.fiap.rei_dos_piratas.domain.entity.ItemProdutoPedido;
import br.com.fiap.rei_dos_piratas.domain.entity.Pagamento;
import br.com.fiap.rei_dos_piratas.domain.entity.Pedido;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.PedidoOutDto;

import java.util.List;

public class PedidoDtoMapper {

    public static Pedido toEntity(Cliente cliente, Endereco enderecoEntrega, List<ItemProdutoPedido> produtos, Long freteServiceId, TipoPagamentoEnum tipoPagamento) {
        return new Pedido(cliente, enderecoEntrega, produtos, freteServiceId, tipoPagamento);
    }

    /** O campo nota_fiscal da resposta traz a chave de acesso, só depois da autorização. */
    private static String chaveDaNotaAutorizada(Pedido pedido) {
        return pedido.getNotaFiscal() != null && pedido.getNotaFiscal().autorizada()
                ? pedido.getNotaFiscal().getChaveAcesso()
                : null;
    }

    public static PedidoOutDto toDto(Pedido pedido) {
        String nomeCliente = pedido.getCliente() != null ? pedido.getCliente().getNomeCompleto() : null;
        String enderecoStr = pedido.getEnderecoEntrega() != null ? pedido.getEnderecoEntrega().toString() : null;
        Pagamento pagamento = pedido.getPagamento();

        return new PedidoOutDto(
                pedido.getId(),
                pedido.getDataPedido(),
                pedido.getDataEntrega(),
                pedido.getDataPrevisaoEntrega(),
                pedido.getDataCancelamento(),
                pedido.getValorTotal(),
                pedido.getValorFrete(),
                pedido.getStatus(),
                pedido.getProdutosAdicionados()
                        .stream()
                        .map(ItemProdutoDtoMapper::toDto)
                        .toList(),
                nomeCliente,
                enderecoStr,
                chaveDaNotaAutorizada(pedido),
                pedido.getPedidoFrete(),
                pedido.getProtocoloEnvio(),
                pedido.getStatusEnvio(),
                pedido.getTracking(),
                pedido.getTrackingUrl(),
                pedido.getTipoPagamento(),
                pagamento != null ? pagamento.getValorLiquido() : null,
                pagamento != null ? pagamento.getIdCobranca() : null,
                pagamento != null ? pagamento.getUrlBoleto() : null,
                pagamento != null ? pagamento.getStatus() : null,
                pedido.getCodigoCupom(),
                pedido.getDescontoItens(),
                pedido.getDescontoFrete()
        );
    }

    private PedidoDtoMapper() {}
}
