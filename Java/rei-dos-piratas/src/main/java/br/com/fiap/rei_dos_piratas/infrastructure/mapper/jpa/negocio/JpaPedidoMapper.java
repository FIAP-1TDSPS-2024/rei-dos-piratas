package br.com.fiap.rei_dos_piratas.infrastructure.mapper.jpa.negocio;

import br.com.fiap.rei_dos_piratas.domain.entity.Pedido;
import br.com.fiap.rei_dos_piratas.infrastructure.entity.negocio.JpaPedidoEntity;
import br.com.fiap.rei_dos_piratas.infrastructure.mapper.jpa.endereco.JpaEnderecoMapper;
import br.com.fiap.rei_dos_piratas.infrastructure.mapper.jpa.fiscal.JpaNotaFiscalMapper;
import br.com.fiap.rei_dos_piratas.infrastructure.mapper.jpa.usuarios.JpaClienteMapper;

import java.math.BigDecimal;

public class JpaPedidoMapper {

    public static Pedido toEntity(JpaPedidoEntity jpaPedidoEntity) {
        Pedido pedido = new Pedido(
                jpaPedidoEntity.getId(),
                jpaPedidoEntity.getDataPedido(),
                jpaPedidoEntity.getDataEntrega(),
                jpaPedidoEntity.getDataPrevisaoEntrega(),
                jpaPedidoEntity.getDataCancelamento(),
                jpaPedidoEntity.getValorTotal(),
                jpaPedidoEntity.getValorFrete(),
                jpaPedidoEntity.getStatus(),
                JpaClienteMapper
                        .toEntity(jpaPedidoEntity.getCliente()),
                jpaPedidoEntity
                        .getProdutosAdicionados()
                        .stream()
                        .map(JpaItemProdutoMapper::toEntity)
                        .toList(),
                JpaEnderecoMapper.toEntity(jpaPedidoEntity.getEnderecoEntrega()),
                jpaPedidoEntity.getServicoEntrega(),
                JpaNotaFiscalMapper.toEntity(jpaPedidoEntity.getNotaFiscal()),
                jpaPedidoEntity.getPedidoFrete(),
                jpaPedidoEntity.getProtocoloEnvio(),
                jpaPedidoEntity.getStatusEnvio(),
                jpaPedidoEntity.getTracking(),
                jpaPedidoEntity.getTrackingUrl(),
                JpaPagamentoMapper.toEntity(jpaPedidoEntity.getPagamento()));
        pedido.setCupomId(jpaPedidoEntity.getCupomId());
        pedido.setCodigoCupom(jpaPedidoEntity.getCodigoCupom());
        pedido.setDescontoItens(jpaPedidoEntity.getDescontoItens());
        pedido.setDescontoFrete(jpaPedidoEntity.getDescontoFrete());
        return pedido;
    }

    public static JpaPedidoEntity toJpaEntity(Pedido pedido) {
        JpaPedidoEntity jpaPedido = new JpaPedidoEntity(
                pedido.getId(),
                pedido.getDataPedido(),
                pedido.getDataEntrega(),
                pedido.getDataPrevisaoEntrega(),
                pedido.getDataCancelamento(),
                pedido.getValorTotal(),
                pedido.getValorFrete(),
                pedido.getStatus(),
                JpaClienteMapper.toJpaEntity(
                        pedido.getCliente(),
                        JpaCarrinhoMapper
                                .toJpaEntity(pedido
                                        .getCliente()
                                        .getCarrinho())),
                pedido.getProdutosAdicionados()
                        .stream()
                        .map(JpaItemProdutoMapper::toJpaProdutosPedidosEntity)
                        .collect(java.util.stream.Collectors.toCollection(java.util.ArrayList::new)),
                JpaEnderecoMapper.toJpaEntity(pedido.getEnderecoEntrega()),
                pedido.getServicoEntrega(),
                null,
                pedido.getPedidoFrete(),
                pedido.getProtocoloEnvio(),
                pedido.getStatusEnvio(),
                pedido.getTracking(),
                pedido.getTrackingUrl(),
                null);

        jpaPedido
                .getProdutosAdicionados()
                .forEach(produtosPedido -> produtosPedido.setPedido(jpaPedido));

        jpaPedido.setCupomId(pedido.getCupomId());
        jpaPedido.setDescontoItens(pedido.getDescontoItens() == null ? BigDecimal.ZERO : pedido.getDescontoItens());
        jpaPedido.setDescontoFrete(pedido.getDescontoFrete() == null ? BigDecimal.ZERO : pedido.getDescontoFrete());
        jpaPedido.setPagamento(JpaPagamentoMapper.toJpaEntity(pedido.getPagamento(), jpaPedido));
        jpaPedido.setNotaFiscal(JpaNotaFiscalMapper.toJpaEntity(pedido.getNotaFiscal(), jpaPedido));

        return jpaPedido;
    }

    private JpaPedidoMapper() {}
}
