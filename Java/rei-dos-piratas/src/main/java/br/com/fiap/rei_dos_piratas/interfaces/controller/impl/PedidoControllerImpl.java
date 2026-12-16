package br.com.fiap.rei_dos_piratas.interfaces.controller.impl;

import br.com.fiap.rei_dos_piratas.application.service.ClienteService;
import br.com.fiap.rei_dos_piratas.application.service.EnderecoService;
import br.com.fiap.rei_dos_piratas.application.service.PedidoService;
import br.com.fiap.rei_dos_piratas.application.service.ProdutoService;
import br.com.fiap.rei_dos_piratas.application.service.UsuarioAtualService;
import br.com.fiap.rei_dos_piratas.domain.Enum.StatusEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.TipoPagamentoEnum;
import br.com.fiap.rei_dos_piratas.domain.entity.*;
import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import br.com.fiap.rei_dos_piratas.interfaces.mapper.negocio.PagamentoCartaoCreditoMapper;
import br.com.fiap.rei_dos_piratas.interfaces.mapper.negocio.PedidoDtoMapper;
import br.com.fiap.rei_dos_piratas.interfaces.controller.PedidoController;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.PedidoInDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.PedidoOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.pagamento.BoletoOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.pagamento.EstornoOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.mapper.negocio.EstornoDtoMapper;
import br.com.fiap.rei_dos_piratas.interfaces.dto.pagamento.PixQrCodeOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.mapper.negocio.PixQrCodeDtoMapper;
import br.com.fiap.rei_dos_piratas.interfaces.mapper.negocio.BoletoDtoMapper;

import java.util.List;
import java.util.Map;

public class PedidoControllerImpl implements PedidoController {

    private final PedidoService service;

    private final ClienteService clienteService;

    private final ProdutoService produtoService;

    private final EnderecoService enderecoService;

    private final UsuarioAtualService usuarioAtual;

    private final br.com.fiap.rei_dos_piratas.application.service.NotaFiscalService notaFiscalService;

    public PedidoControllerImpl(PedidoService service, ClienteService clienteService, ProdutoService produtoService, EnderecoService enderecoService, UsuarioAtualService usuarioAtual,
                                br.com.fiap.rei_dos_piratas.application.service.NotaFiscalService notaFiscalService) {
        this.notaFiscalService = notaFiscalService;
        this.usuarioAtual = usuarioAtual;
        this.service = service;
        this.clienteService = clienteService;
        this.produtoService = produtoService;
        this.enderecoService = enderecoService;
    }

    @Override
    public Page<PedidoOutDto> findAllByCliente(int pageNumber, int pageSize) {
        Page<Pedido> pedidosPage = this.service.findAll(pageNumber, pageSize);

        List<PedidoOutDto> pedidos = pedidosPage
                .pageItems()
                .stream()
                .map(PedidoDtoMapper::toDto)
                .toList();

        return new Page<PedidoOutDto>(
                pedidosPage.numberOfPages(),
                pedidosPage.pageNumber(),
                pedidos);
    }

    @Override
    public Page<PedidoOutDto> findAllByStatus(int pageNumber, int pageSize, StatusEnum status) {
        Page<Pedido> pedidosPage = this.service.findAllByStatus(pageNumber, pageSize, status);

        List<PedidoOutDto> pedidos = pedidosPage
                .pageItems()
                .stream()
                .map(PedidoDtoMapper::toDto)
                .toList();

        return new Page<PedidoOutDto>(
                pedidosPage.numberOfPages(),
                pedidosPage.pageNumber(),
                pedidos);
    }

    @Override
    public PedidoOutDto findById(Long id) {
        Pedido pedido = this.service.findById(id);
        return PedidoDtoMapper.toDto(pedido);
    }

    @Override
    public br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.SimulacaoPedidoOutDto simularPedido(PedidoInDto pedido) {
        Pedido simulado = this.service.simularPedido(this.montarPedido(pedido));
        java.math.BigDecimal subtotal = simulado.getProdutosAdicionados().stream()
                .map(ItemProdutoPedido::subtotal)
                .reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add);
        return new br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.SimulacaoPedidoOutDto(subtotal,
                simulado.getValorFrete(), simulado.getDescontoItens(), simulado.getDescontoFrete(),
                simulado.getValorTotal(), simulado.getCodigoCupom());
    }

    /** Pedido do cliente logado com os itens, o endereço, o frete escolhido e o cupom informado. */
    private Pedido montarPedido(PedidoInDto pedido) {
        Cliente cliente = clienteService.findById(this.usuarioAtual.identidade().id());

        List<ItemProdutoPedido> items = pedido
                .produtosAdicionados()
                .stream()
                .map(item ->
                        new ItemProdutoPedido(
                                this.produtoService.findById(item.produtoId()),
                                item.quantidade())).toList();

        Endereco enderecoEntrega = this.enderecoService.findById(pedido.EnderecoEntregaId());

        Pedido pedidoEntity = PedidoDtoMapper.toEntity(cliente, enderecoEntrega, items, pedido.freteServiceId(), pedido.tipoPagamento());
        pedidoEntity.setCodigoCupom(pedido.codigoCupom());
        return pedidoEntity;
    }

    @Override
    public PedidoOutDto fazerPedido(PedidoInDto pedido, String ipRemoto) {
        Pedido pedidoEntity = this.montarPedido(pedido);

        if (pedidoEntity.getTipoPagamento().equals(TipoPagamentoEnum.CREDIT_CARD)) {

            if (pedido.cartao() == null) {
                throw new RegraDeNegocioException("Informe o cartão de crédito para pagamento com cartão");
            }
            else{
                PagamentoCartao pagamentoCartao = PagamentoCartaoCreditoMapper.toEntity(pedido.cartao(), ipRemoto);

                return PedidoDtoMapper.toDto(
                        this.service.fazerPedido(pedidoEntity, pagamentoCartao));
            }
        }

        return PedidoDtoMapper.toDto(
                this.service.fazerPedido(pedidoEntity));
    }

    @Override
    public String organizarPedidosParaEnvio(List<Long> pedidos) {
        return this.service.organizarPedidosParaEnvio(pedidos);
    }

    @Override
    public Map<Long, String> gerarEtiquetasParaEnvio(List<Long> pedidos) {
        return this.service.gerarEtiquetasParaEnvio(pedidos);
    }

    @Override
    public String imprimirEtiquetasEnvio(List<Long> pedidos) {
        return this.service.imprimirEtiquetasEnvio(pedidos);
    }


    @Override
    public PedidoOutDto cancelarPedido(Long id) {
        return PedidoDtoMapper.toDto(
                this.service.cancelarPedido(id));
    }

    @Override
    public PixQrCodeOutDto obterQrCodeCobrancaPix(Long id) {
        return PixQrCodeDtoMapper.toDto(this.service.obterQrCodeCobrancaPix(id));
    }

    @Override
    public List<EstornoOutDto> listarEstornos(Long id) {
        return this.service.listarEstornos(id).stream().map(EstornoDtoMapper::toDto).toList();
    }

    @Override
    public br.com.fiap.rei_dos_piratas.interfaces.dto.fiscal.NotaFiscalOutDto findNotaFiscal(Long id) {
        return br.com.fiap.rei_dos_piratas.interfaces.mapper.fiscal.NotaFiscalDtoMapper.toDto(
                this.service.findById(id).getNotaFiscal());
    }

    @Override
    public byte[] baixarDanfe(Long id) {
        // findById confere que o pedido é do cliente logado (ou que é funcionário) antes de buscar o PDF
        this.service.findById(id);
        return this.notaFiscalService.baixarDanfe(id);
    }

    @Override
    public List<PedidoOutDto> listarPedidosComNotaACancelar() {
        return this.notaFiscalService.listarPedidosComNotaACancelar().stream().map(PedidoDtoMapper::toDto).toList();
    }

    @Override
    public br.com.fiap.rei_dos_piratas.interfaces.dto.fiscal.NotaFiscalOutDto cancelarNotaFiscal(Long id) {
        this.service.findById(id);
        this.notaFiscalService.cancelarNotaDePedidoCancelado(id);
        return this.findNotaFiscal(id);
    }

    /** O {@code findById} confere o acesso ao pedido antes de consultar o emissor. */
    @Override
    public br.com.fiap.rei_dos_piratas.interfaces.dto.fiscal.NotaFiscalOutDto atualizarNotaFiscal(Long id) {
        this.service.findById(id);
        this.notaFiscalService.atualizarSituacao(id);
        return this.findNotaFiscal(id);
    }

    @Override
    public BoletoOutDto obterBoleto(Long id) {
        return BoletoDtoMapper.toDto(this.service.obterBoleto(id));
    }
}
