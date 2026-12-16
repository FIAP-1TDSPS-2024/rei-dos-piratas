package br.com.fiap.rei_dos_piratas.interfaces.controller.impl;

import br.com.fiap.rei_dos_piratas.application.service.ClienteService;
import br.com.fiap.rei_dos_piratas.application.service.EnderecoService;
import br.com.fiap.rei_dos_piratas.application.service.PedidoService;
import br.com.fiap.rei_dos_piratas.application.service.ProdutoService;
import br.com.fiap.rei_dos_piratas.application.service.UsuarioAtualService;
import br.com.fiap.rei_dos_piratas.domain.Enum.TipoConta;
import br.com.fiap.rei_dos_piratas.domain.Enum.CategoriaEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.CondicaoEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.SexoEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.StatusEnum;
import br.com.fiap.rei_dos_piratas.domain.entity.*;
import br.com.fiap.rei_dos_piratas.interfaces.controller.PedidoController;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.ItemProdutoInDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.PedidoInDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.PedidoOutDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class PedidoControllerImplTest {

    private PedidoService pedidoService;
    private ClienteService clienteService;
    private ProdutoService produtoService;
    private EnderecoService enderecoService;
    private PedidoController pedidoController;
    private UsuarioAtualService usuarioAtual;
    private br.com.fiap.rei_dos_piratas.application.service.NotaFiscalService notaFiscalService;

    @BeforeEach
    void setUp() {
        this.pedidoService = mock(PedidoService.class);
        this.clienteService = mock(ClienteService.class);
        this.produtoService = mock(ProdutoService.class);
        this.enderecoService = mock(EnderecoService.class);
        this.usuarioAtual = mock(UsuarioAtualService.class);
        when(usuarioAtual.identidade()).thenReturn(new IdentidadeConta(TipoConta.CLIENTE, 1L));
        this.notaFiscalService = mock(br.com.fiap.rei_dos_piratas.application.service.NotaFiscalService.class);
        this.pedidoController = new PedidoControllerImpl(pedidoService, clienteService, produtoService, enderecoService, usuarioAtual,
                notaFiscalService);
    }

    private Cliente criarCliente() {
        Perfil perfilCliente = new Perfil(1L, "CLIENT", "Perfil de cliente", null);
        return new Cliente(
                1L,
                "jonasdasneves",
                "Jonas da Silva Campos Melo",
                "jonas@gmail.com",
                "SenhaSegura123",
                true,
                LocalDate.now(),
                perfilCliente,
                LocalDate.of(2000, 3, 16),
                SexoEnum.M,
                "52998224725",
                "11999999999",
                new Carrinho());
    }

    private Endereco criarEndereco() {
        Estado estado = new Estado(1L, "Sao Paulo", "SP");
        Cidade cidade = new Cidade(1L, "Sao Paulo", estado);
        return new Endereco(1L, 12345, "12345678", "Avenida Paulista", "Bela Vista", true, cidade, "Brasil", "BR", null);
    }

    private Produto criarProduto() {
        Perfil perfilFuncionario = new Perfil(1L, "FUNCIONARIO", "Perfil de funcionário", null);
        Funcionario funcionario = new Funcionario(
                "vendedor01",
                1L,
                "Joao Vendedor",
                "joao@gmail.com",
                "senha123",
                true,
                LocalDate.now(),
                perfilFuncionario,
                null,
                BigDecimal.valueOf(2000));

        return new Produto(
                1L,
                "Action Figure One Piece Luffy Gear 5",
                "Action figure do Luffy em alta qualidade com detalhes incriveis",
                "Eiichiro Oda",
                CategoriaEnum.AVENTURA,
                "http://imagem.com/luffy.jpg",
                BigDecimal.valueOf(100),
                BigDecimal.valueOf(120),
                3,
                BigDecimal.valueOf(20),
                BigDecimal.valueOf(15),
                BigDecimal.valueOf(2),
                BigDecimal.valueOf(3),
                CondicaoEnum.NOVO,
                funcionario);
    }

    private static final Long FRETE_SERVICE_ID = 3L;

    private Pedido criarPedido(StatusEnum status) {
        Pedido pedido = new Pedido();
        pedido.setId(1L);
        pedido.setDataPedido(LocalDate.now());
        pedido.setStatus(status);
        pedido.setCliente(criarCliente());
        pedido.setEnderecoEntrega(criarEndereco());
        pedido.setValorFrete(BigDecimal.valueOf(21.19));
        pedido.setValorTotal(BigDecimal.valueOf(221.19));
        pedido.setServicoEntrega(3L);
        pedido.setProdutosAdicionados(List.of(new ItemProdutoPedido(criarProduto(), 2)));
        return pedido;
    }

    @Test
    void findAllByCliente() {
        Page<Pedido> page = new Page<>(1, 0, List.of(criarPedido(StatusEnum.AGUARDANDO_PAGAMENTO)));
        when(pedidoService.findAll(0, 10)).thenReturn(page);

        Page<PedidoOutDto> result = pedidoController.findAllByCliente(0, 10);

        verify(pedidoService, times(1)).findAll(0, 10);
        assertThat(result.pageItems()).hasSize(1);
        assertThat(result.pageItems().get(0).status()).isEqualTo(StatusEnum.AGUARDANDO_PAGAMENTO);
    }

    @Test
    void findById() {
        when(pedidoService.findById(1L)).thenReturn(criarPedido(StatusEnum.AGUARDANDO_PAGAMENTO));

        PedidoOutDto result = pedidoController.findById(1L);

        verify(pedidoService, times(1)).findById(1L);
        assertThat(result.id()).isEqualTo(1L);
    }

    @Test
    void fazerPedido() {
        Cliente cliente = criarCliente();
        Endereco endereco = criarEndereco();
        Produto produto = criarProduto();
        Pedido pedidoCriado = criarPedido(StatusEnum.AGUARDANDO_PAGAMENTO);

        PedidoInDto inDto = new PedidoInDto(
                FRETE_SERVICE_ID,
                1L,
                List.of(new ItemProdutoInDto(1L, 2)),
                br.com.fiap.rei_dos_piratas.domain.Enum.TipoPagamentoEnum.PIX
        );

        when(clienteService.findById(1L)).thenReturn(cliente);
        when(enderecoService.findById(1L)).thenReturn(endereco);
        when(produtoService.findById(1L)).thenReturn(produto);
        when(pedidoService.fazerPedido(any(Pedido.class))).thenReturn(pedidoCriado);

        PedidoOutDto result = pedidoController.fazerPedido(inDto, "200.1.2.3");

        verify(clienteService, times(1)).findById(1L);
        verify(enderecoService, times(1)).findById(1L);
        verify(produtoService, times(1)).findById(1L);
        verify(pedidoService, times(1)).fazerPedido(any(Pedido.class));
        assertThat(result.status()).isEqualTo(StatusEnum.AGUARDANDO_PAGAMENTO);
    }

    @Test
    void simularPedido_DevolveOsValoresCalculadosPeloServico() {
        PedidoInDto inDto = new PedidoInDto(FRETE_SERVICE_ID, 1L, List.of(new ItemProdutoInDto(1L, 2)),
                br.com.fiap.rei_dos_piratas.domain.Enum.TipoPagamentoEnum.PIX, null, "natal");
        when(clienteService.findById(1L)).thenReturn(criarCliente());
        when(enderecoService.findById(1L)).thenReturn(criarEndereco());
        when(produtoService.findById(1L)).thenReturn(criarProduto());
        List<String> codigoRecebido = new java.util.ArrayList<>();
        when(pedidoService.simularPedido(any(Pedido.class))).thenAnswer(inv -> {
            Pedido p = inv.getArgument(0);
            codigoRecebido.add(p.getCodigoCupom());
            p.setValorFrete(new java.math.BigDecimal("20.00"));
            p.aplicarCupom(7L, "NATAL", new br.com.fiap.rei_dos_piratas.domain.entity.cupom.AplicacaoCupom(
                    List.of(new java.math.BigDecimal("10.00")), new java.math.BigDecimal("5.00")));
            p.setValorTotal(p.calcularValorTotal());
            return p;
        });

        var simulacao = pedidoController.simularPedido(inDto);

        org.mockito.ArgumentCaptor<Pedido> captor = org.mockito.ArgumentCaptor.forClass(Pedido.class);
        verify(pedidoService).simularPedido(captor.capture());
        assertThat(codigoRecebido).containsExactly("natal");
        java.math.BigDecimal subtotal = captor.getValue().getProdutosAdicionados().getFirst().subtotal();
        assertThat(simulacao.subtotal()).isEqualByComparingTo(subtotal);
        assertThat(simulacao.valorFrete()).isEqualByComparingTo("20.00");
        assertThat(simulacao.descontoItens()).isEqualByComparingTo("10.00");
        assertThat(simulacao.descontoFrete()).isEqualByComparingTo("5.00");
        assertThat(simulacao.valorTotal()).isEqualByComparingTo(subtotal.add(new java.math.BigDecimal("5.00")));
        assertThat(simulacao.codigoCupom()).isEqualTo("NATAL");
        verify(pedidoService, never()).fazerPedido(any(Pedido.class));
    }

    @Test
    void fazerPedido_RepassaOCodigoDoCupomAoPedido() {
        PedidoInDto inDto = new PedidoInDto(FRETE_SERVICE_ID, 1L, List.of(new ItemProdutoInDto(1L, 2)),
                br.com.fiap.rei_dos_piratas.domain.Enum.TipoPagamentoEnum.PIX, null, "natal10");
        when(clienteService.findById(1L)).thenReturn(criarCliente());
        when(enderecoService.findById(1L)).thenReturn(criarEndereco());
        when(produtoService.findById(1L)).thenReturn(criarProduto());
        when(pedidoService.fazerPedido(any(Pedido.class))).thenReturn(criarPedido(StatusEnum.AGUARDANDO_PAGAMENTO));

        pedidoController.fazerPedido(inDto, "200.1.2.3");

        org.mockito.ArgumentCaptor<Pedido> captor = org.mockito.ArgumentCaptor.forClass(Pedido.class);
        verify(pedidoService).fazerPedido(captor.capture());
        assertThat(captor.getValue().getCodigoCupom()).isEqualTo("natal10");
    }

    @Test
    void fazerPedido_CartaoSemDadosDoCartaoDeveLancarRegraDeNegocioSemChamarOServico() {
        // Arrange
        PedidoInDto inDto = new PedidoInDto(
                FRETE_SERVICE_ID,
                1L,
                List.of(new ItemProdutoInDto(1L, 2)),
                br.com.fiap.rei_dos_piratas.domain.Enum.TipoPagamentoEnum.CREDIT_CARD,
                null);
        when(clienteService.findById(1L)).thenReturn(criarCliente());
        when(enderecoService.findById(1L)).thenReturn(criarEndereco());
        when(produtoService.findById(1L)).thenReturn(criarProduto());

        // Act & Assert
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> pedidoController.fazerPedido(inDto, "200.1.2.3"))
                .isInstanceOf(br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException.class);
        verifyNoInteractions(pedidoService);
    }

    @Test
    void cancelarPedido() {
        Pedido cancelado = criarPedido(StatusEnum.CANCELADO);
        cancelado.setDataCancelamento(LocalDate.now());
        when(pedidoService.cancelarPedido(1L)).thenReturn(cancelado);

        PedidoOutDto result = pedidoController.cancelarPedido(1L);

        verify(pedidoService, times(1)).cancelarPedido(1L);
        assertThat(result.status()).isEqualTo(StatusEnum.CANCELADO);
    }

    @Test
    void fazerPedido_CartaoDeveRepassarOIpDoCompradorAoServico() {
        // Arrange
        PedidoInDto inDto = new PedidoInDto(
                FRETE_SERVICE_ID,
                1L,
                List.of(new ItemProdutoInDto(1L, 2)),
                br.com.fiap.rei_dos_piratas.domain.Enum.TipoPagamentoEnum.CREDIT_CARD,
                new br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.CartaoPedidoInDto(5L, null, null, null, null, null, 1));
        when(clienteService.findById(1L)).thenReturn(criarCliente());
        when(enderecoService.findById(1L)).thenReturn(criarEndereco());
        when(produtoService.findById(1L)).thenReturn(criarProduto());
        when(pedidoService.fazerPedido(any(Pedido.class), any(PagamentoCartao.class))).thenReturn(criarPedido(StatusEnum.AGUARDANDO_PAGAMENTO));

        // Act
        pedidoController.fazerPedido(inDto, "200.1.2.3");

        // Assert
        org.mockito.ArgumentCaptor<PagamentoCartao> captor = org.mockito.ArgumentCaptor.forClass(PagamentoCartao.class);
        verify(pedidoService).fazerPedido(any(Pedido.class), captor.capture());
        assertThat(captor.getValue().ipRemoto()).isEqualTo("200.1.2.3");
    }

    @Test
    void obterBoleto_DeveConverterOsDadosDoBoletoParaDto() {
        // Arrange
        when(pedidoService.obterBoleto(1L)).thenReturn(new DadosBoleto(
                "00190000090123456789012345678901234567890123", "00191234500000221190000001234567890123456789",
                "https://sandbox.asaas.com/b/pdf/pay_boleto", LocalDate.of(2026, 11, 2)));

        // Act
        var boleto = pedidoController.obterBoleto(1L);

        // Assert
        assertThat(boleto.linhaDigitavel()).isEqualTo("00190000090123456789012345678901234567890123");
        assertThat(boleto.codigoBarras()).isEqualTo("00191234500000221190000001234567890123456789");
        assertThat(boleto.urlBoleto()).isEqualTo("https://sandbox.asaas.com/b/pdf/pay_boleto");
        assertThat(boleto.dataVencimento()).isEqualTo(LocalDate.of(2026, 11, 2));
    }

    // ---- nota fiscal ----

    private br.com.fiap.rei_dos_piratas.domain.entity.fiscal.NotaFiscal notaRejeitada() {
        br.com.fiap.rei_dos_piratas.domain.entity.fiscal.NotaFiscal nota =
                br.com.fiap.rei_dos_piratas.domain.entity.fiscal.NotaFiscal.venda(10L);
        nota.setIdDocumento("nf_10");
        nota.aplicarSituacao(new br.com.fiap.rei_dos_piratas.domain.gateway.SituacaoNotaFiscal("nf_10",
                br.com.fiap.rei_dos_piratas.domain.Enum.StatusNotaFiscalEnum.REJEITADA, null, null, null, null, "778", "NCM inexistente"));
        return nota;
    }

    @Test
    void findNotaFiscalDeveMapearASituacaoDaNota() {
        Pedido pedido = new Pedido();
        pedido.setId(10L);
        pedido.setNotaFiscal(notaRejeitada());
        when(pedidoService.findById(10L)).thenReturn(pedido);

        var nota = pedidoController.findNotaFiscal(10L);

        assertThat(nota.status()).isEqualTo(br.com.fiap.rei_dos_piratas.domain.Enum.StatusNotaFiscalEnum.REJEITADA);
        assertThat(nota.codigoRejeicao()).isEqualTo("778");
        assertThat(nota.motivoRejeicao()).isEqualTo("NCM inexistente");
        assertThat(nota.xmlGuardado()).isFalse();
    }

    @Test
    void findNotaFiscalDePedidoSemNotaDeveSerNulo() {
        Pedido pedido = new Pedido();
        pedido.setId(10L);
        when(pedidoService.findById(10L)).thenReturn(pedido);

        assertThat(pedidoController.findNotaFiscal(10L)).isNull();
    }

    @Test
    void atualizarNotaFiscalConfereOAcessoAoPedidoAntesDeConsultar() {
        Pedido pedido = new Pedido();
        pedido.setId(10L);
        pedido.setNotaFiscal(notaRejeitada());
        when(pedidoService.findById(10L)).thenReturn(pedido);

        pedidoController.atualizarNotaFiscal(10L);

        var ordem = inOrder(pedidoService, notaFiscalService);
        ordem.verify(pedidoService).findById(10L);
        ordem.verify(notaFiscalService).atualizarSituacao(10L);
    }

    @Test
    void atualizarNotaFiscalSemAcessoNaoConsulta() {
        when(pedidoService.findById(10L)).thenThrow(new br.com.fiap.rei_dos_piratas.domain.exceptions.ResourceNotFoundException("não encontrado"));

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> pedidoController.atualizarNotaFiscal(10L))
                .isInstanceOf(br.com.fiap.rei_dos_piratas.domain.exceptions.ResourceNotFoundException.class);
        verify(notaFiscalService, never()).atualizarSituacao(any());
    }

    @Test
    void baixarDanfeConfereOAcessoAoPedidoAntesDeBuscar() {
        Pedido pedido = new Pedido();
        pedido.setId(10L);
        when(pedidoService.findById(10L)).thenReturn(pedido);
        byte[] pdf = {37, 80, 68, 70};
        when(notaFiscalService.baixarDanfe(10L)).thenReturn(pdf);

        assertThat(pedidoController.baixarDanfe(10L)).isEqualTo(pdf);

        var ordem = inOrder(pedidoService, notaFiscalService);
        ordem.verify(pedidoService).findById(10L);
        ordem.verify(notaFiscalService).baixarDanfe(10L);
    }

    @Test
    void baixarDanfeDePedidoDeOutroClienteNaoBusca() {
        when(pedidoService.findById(10L)).thenThrow(new br.com.fiap.rei_dos_piratas.domain.exceptions.ResourceNotFoundException("não encontrado"));

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> pedidoController.baixarDanfe(10L))
                .isInstanceOf(br.com.fiap.rei_dos_piratas.domain.exceptions.ResourceNotFoundException.class);
        verify(notaFiscalService, never()).baixarDanfe(any());
    }

    @Test
    void cancelarNotaFiscalConfereOAcessoEDelega() {
        Pedido pedido = new Pedido();
        pedido.setId(10L);
        pedido.setNotaFiscal(notaRejeitada());
        when(pedidoService.findById(10L)).thenReturn(pedido);

        pedidoController.cancelarNotaFiscal(10L);

        var ordem = inOrder(pedidoService, notaFiscalService);
        ordem.verify(pedidoService).findById(10L);
        ordem.verify(notaFiscalService).cancelarNotaDePedidoCancelado(10L);
    }
}
