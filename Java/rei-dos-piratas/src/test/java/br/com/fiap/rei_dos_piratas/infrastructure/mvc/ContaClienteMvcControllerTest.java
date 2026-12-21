package br.com.fiap.rei_dos_piratas.infrastructure.mvc;

import static org.mockito.Mockito.never;
import static org.hamcrest.Matchers.matchesPattern;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.QuantidadeCarrinhoInDto;
import br.com.fiap.rei_dos_piratas.domain.Enum.*;
import br.com.fiap.rei_dos_piratas.domain.entity.Page;
import br.com.fiap.rei_dos_piratas.domain.exceptions.EstoqueInsuficienteException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.PagamentoRecusadoException;
import br.com.fiap.rei_dos_piratas.interfaces.controller.*;
import br.com.fiap.rei_dos_piratas.interfaces.dto.endereco.EnderecoInDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.endereco.EnderecoOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.frete.consulta.ConsultaFreteDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.frete.consulta.OpcaoFreteOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.*;
import br.com.fiap.rei_dos_piratas.interfaces.dto.pagamento.BoletoOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.pagamento.PixQrCodeOutDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Telas do cliente: carrinho, checkout e pagamento. Renderiza os templates reais (erro de Thymeleaf quebra o teste).
 * Permissões da rota ficam no PermissoesIntegrationTest.
 */
@WebMvcTest(ContaClienteMvcController.class)
@AutoConfigureMockMvc(addFilters = false)
@WithMockUser(roles = {"ENDERECO_MANAGE", "PEDIDO_CREATE", "PEDIDO_READ"})
class ContaClienteMvcControllerTest {

    @Autowired MockMvc mvc;
    @MockBean CarrinhoController carrinho;
    @MockBean EnderecoController enderecos;
    @MockBean CartaoClienteController cartoes;
    @MockBean FreteController frete;
    @MockBean PedidoController pedidos;
    @MockBean DevolucaoController devolucoes;

    private final ProdutoOutDto manga = new ProdutoOutDto(7L, "One Piece Vol. 1", "Volume 1", "Eiichiro Oda",
            CategoriaEnum.AVENTURA, "https://example.com/op1.jpg", new BigDecimal("45.90"), new BigDecimal("45.90"),
            10, new BigDecimal("2"), new BigDecimal("13"), new BigDecimal("19"), new BigDecimal("0.2"), CondicaoEnum.NOVO);
    private final EnderecoOutDto casa = new EnderecoOutDto(3L, 45, "01001000", "Praça da Sé", "Sé", 1L, "São Paulo", 1L, "São Paulo", "SP");

    @BeforeEach
    void carrinhoComUmItem() {
        when(carrinho.visualizarCarrinho()).thenReturn(new CarrinhoOutDto(1L, List.of(new ItemProdutoOutDto(manga, 2))));
        when(enderecos.findAll(anyInt(), anyInt())).thenReturn(new Page<>(1, 0, List.of(casa)));
        when(cartoes.listarCartoesDoClienteAtual()).thenReturn(List.of(new CartaoClienteOutDto(5L, "VISA", "1234", LocalDateTime.now())));
    }

    private PedidoOutDto pedido(TipoPagamentoEnum tipo, StatusEnum status, StatusPagamentoEnum statusPagamento) {
        return new PedidoOutDto(10L, LocalDate.now(), null, null, null, new BigDecimal("113.00"), new BigDecimal("21.20"),
                status, List.of(new ItemProdutoOutDto(manga, 2, new BigDecimal("45.90"), 31L)), "Cliente", "Praça da Sé, 45",
                null, null, null, null, null, null, tipo, null, "pay_1", null, statusPagamento);
    }

    // ---- Carrinho ----

    @Test
    void carrinhoDeveMostrarOsItensEOTotal() throws Exception {
        mvc.perform(get("/web/conta/carrinho"))
                .andExpect(status().isOk())
                .andExpect(view().name("conta/carrinho"))
                .andExpect(model().attribute("total", new BigDecimal("91.80")))
                .andExpect(content().string(containsString("One Piece Vol. 1")));
    }

    @Test
    void adicionarAoCarrinhoDeveDelegarERedirecionarParaOCarrinho() throws Exception {
        mvc.perform(post("/web/conta/carrinho/adicionar").param("produtoId", "7").param("quantidade", "2"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/web/conta/carrinho"));

        verify(carrinho).adicionarProduto(new ItemProdutoInDto(7L, 2));
    }

    @Test
    void adicionarSemEstoqueDeveMostrarOErroNoCarrinho() throws Exception {
        when(carrinho.adicionarProduto(any())).thenThrow(new EstoqueInsuficienteException("Estoque insuficiente!"));

        mvc.perform(post("/web/conta/carrinho/adicionar").param("produtoId", "7").param("quantidade", "50"))
                .andExpect(redirectedUrl("/web/conta/carrinho"))
                .andExpect(flash().attribute("errorMessage", "Estoque insuficiente!"));
    }

    @Test
    void removerDoCarrinhoDeveDelegar() throws Exception {
        mvc.perform(post("/web/conta/carrinho/remover").param("produtoId", "7").param("quantidade", "1"))
                .andExpect(redirectedUrl("/web/conta/carrinho"));

        verify(carrinho).removerProduto(new ItemProdutoInDto(7L, 1));
    }

    // ---- Checkout ----

    @Test
    void checkoutComCarrinhoVazioDeveVoltarAoCarrinho() throws Exception {
        when(carrinho.visualizarCarrinho()).thenReturn(new CarrinhoOutDto(1L, List.of()));

        mvc.perform(get("/web/conta/checkout"))
                .andExpect(redirectedUrl("/web/conta/carrinho"))
                .andExpect(flash().attributeExists("errorMessage"));
    }

    @Test
    void checkoutSemEnderecoEscolhidoListaOsEnderecosSemCotarFrete() throws Exception {
        mvc.perform(get("/web/conta/checkout"))
                .andExpect(status().isOk())
                .andExpect(view().name("conta/checkout"))
                .andExpect(model().attribute("enderecos", List.of(casa)))
                .andExpect(model().attributeDoesNotExist("opcoesFrete"));

        verifyNoInteractions(frete);
    }

    @Test
    void checkoutComEnderecoDeveCotarOFreteDosItensDoCarrinho() throws Exception {
        // Arrange
        when(enderecos.findById(3L)).thenReturn(casa);
        OpcaoFreteOutDto sedex = new OpcaoFreteOutDto(2L, "SEDEX", new BigDecimal("21.20"), new BigDecimal("21.20"),
                BigDecimal.ZERO, "R$", 3, new OpcaoFreteOutDto.Company(1L, "Correios", null));
        when(frete.calcularFreteProdutos(any())).thenReturn(List.of(sedex));

        // Act
        mvc.perform(get("/web/conta/checkout").param("enderecoId", "3"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("opcoesFrete", List.of(sedex)))
                .andExpect(model().attribute("cartoes", hasSize(1)))
                .andExpect(content().string(containsString("SEDEX")));

        // Assert
        ArgumentCaptor<ConsultaFreteDto> captor = ArgumentCaptor.forClass(ConsultaFreteDto.class);
        verify(frete).calcularFreteProdutos(captor.capture());
        assertThat(captor.getValue().cepDestino()).isEqualTo("01001000");
        assertThat(captor.getValue().itens()).containsExactly(new ItemProdutoInDto(7L, 2));
    }

    @Test
    void novoEnderecoDeveSerSalvoEVoltarAoCheckoutComEleEscolhido() throws Exception {
        when(enderecos.save(any())).thenReturn(casa);

        mvc.perform(post("/web/conta/enderecos").param("numero", "45").param("cep", "01001000")
                        .param("logradouro", "Praça da Sé").param("bairro", "Sé").param("cidade", "São Paulo")
                        .param("estadoNome", "São Paulo").param("estadoSigla", "SP"))
                .andExpect(redirectedUrl("/web/conta/checkout?enderecoId=3"));

        verify(enderecos).save(new EnderecoInDto(45, "01001000", "Praça da Sé", "Sé", "São Paulo", "São Paulo", "SP"));
    }

    @Test
    void finalizarComPixDeveCriarOPedidoComOsItensLimparOCarrinhoEIrParaOPagamento() throws Exception {
        // Arrange
        when(pedidos.fazerPedido(any(), any())).thenReturn(pedido(TipoPagamentoEnum.PIX, StatusEnum.AGUARDANDO_PAGAMENTO, StatusPagamentoEnum.PENDENTE));

        // Act
        mvc.perform(post("/web/conta/checkout").param("enderecoId", "3").param("freteServiceId", "2").param("tipoPagamento", "PIX"))
                .andExpect(redirectedUrl("/web/conta/pedidos/10/pagamento"));

        // Assert
        ArgumentCaptor<PedidoInDto> captor = ArgumentCaptor.forClass(PedidoInDto.class);
        verify(pedidos).fazerPedido(captor.capture(), any());
        assertThat(captor.getValue()).isEqualTo(new PedidoInDto(2L, 3L, List.of(new ItemProdutoInDto(7L, 2)), TipoPagamentoEnum.PIX, null));
        verify(carrinho).limparCarrinho();
    }

    @Test
    void finalizarComCupomEnviaOCodigoDoCupom() throws Exception {
        when(pedidos.fazerPedido(any(), any())).thenReturn(pedido(TipoPagamentoEnum.PIX, StatusEnum.AGUARDANDO_PAGAMENTO, StatusPagamentoEnum.PENDENTE));

        mvc.perform(post("/web/conta/checkout").param("enderecoId", "3").param("freteServiceId", "2")
                        .param("tipoPagamento", "PIX").param("codigoCupom", "NATAL10"))
                .andExpect(redirectedUrl("/web/conta/pedidos/10/pagamento"));

        ArgumentCaptor<PedidoInDto> captor = ArgumentCaptor.forClass(PedidoInDto.class);
        verify(pedidos).fazerPedido(captor.capture(), any());
        assertThat(captor.getValue().codigoCupom()).isEqualTo("NATAL10");
    }

    @Test
    void cupomRecusadoNoFinalizarVoltaAoCheckoutComAMensagemSemLimparOCarrinho() throws Exception {
        when(pedidos.fazerPedido(any(), any())).thenThrow(
                new br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException("O cupom expirou."));

        mvc.perform(post("/web/conta/checkout").param("enderecoId", "3").param("freteServiceId", "2")
                        .param("tipoPagamento", "PIX").param("codigoCupom", "VELHO"))
                .andExpect(redirectedUrl("/web/conta/checkout?enderecoId=3"))
                .andExpect(flash().attribute("errorMessage", "O cupom expirou."));
        verify(carrinho, never()).limparCarrinho();
    }

    @Test
    void simulacaoDoCheckoutDevolveOsValoresComOsItensDoCarrinhoEmJson() throws Exception {
        when(pedidos.simularPedido(any())).thenReturn(new br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.SimulacaoPedidoOutDto(
                new BigDecimal("91.80"), new BigDecimal("21.20"), new BigDecimal("9.18"), BigDecimal.ZERO,
                new BigDecimal("103.82"), "NATAL10"));

        mvc.perform(get("/web/conta/checkout/simulacao").param("enderecoId", "3").param("freteServiceId", "2")
                        .param("tipoPagamento", "PIX").param("codigoCupom", "natal10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.desconto_itens").value(9.18))
                .andExpect(jsonPath("$.valor_total").value(103.82))
                .andExpect(jsonPath("$.codigo_cupom").value("NATAL10"));

        ArgumentCaptor<PedidoInDto> captor = ArgumentCaptor.forClass(PedidoInDto.class);
        verify(pedidos).simularPedido(captor.capture());
        assertThat(captor.getValue()).isEqualTo(new PedidoInDto(2L, 3L, List.of(new ItemProdutoInDto(7L, 2)),
                TipoPagamentoEnum.PIX, null, "natal10"));
        verify(pedidos, never()).fazerPedido(any(), any());
    }

    @Test
    void simulacaoComCupomQueNaoSeAplicaResponde400ComAMensagem() throws Exception {
        when(pedidos.simularPedido(any())).thenThrow(
                new br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException("Cupom não encontrado."));

        mvc.perform(get("/web/conta/checkout/simulacao").param("enderecoId", "3").param("freteServiceId", "2")
                        .param("tipoPagamento", "PIX").param("codigoCupom", "NADA"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Cupom não encontrado."));
    }

    @Test
    void checkoutComFreteTemOCampoDeCupomNoFormularioDoPedido() throws Exception {
        String pagina = paginaDoCheckoutComFrete();

        assertThat(pagina).contains("data-cupom");
        assertThat(pagina).containsPattern("<input[^>]*name=\"codigoCupom\"");
        assertThat(pagina).contains("data-cupom-aplicar", "data-cupom-mensagem", "data-cupom-resumo");
    }

    @Test
    void finalizarComCartaoNovoDeveEnviarOCartaoAsParcelasEOIpDoComprador() throws Exception {
        // Arrange
        when(pedidos.fazerPedido(any(), any())).thenReturn(pedido(TipoPagamentoEnum.CREDIT_CARD, StatusEnum.AGUARDANDO_PAGAMENTO, StatusPagamentoEnum.CONFIRMADO));

        // Act
        mvc.perform(post("/web/conta/checkout").param("enderecoId", "3").param("freteServiceId", "2")
                        .param("tipoPagamento", "CREDIT_CARD").param("titular", "JOAO SILVA").param("numero", "4444444444444444")
                        .param("mesValidade", "12").param("anoValidade", "2030").param("cvv", "123").param("parcelas", "2")
                        .header("X-Forwarded-For", "200.1.2.3, 10.0.0.1"))
                .andExpect(redirectedUrl("/web/conta/pedidos/10/pagamento"));

        // Assert
        ArgumentCaptor<PedidoInDto> captor = ArgumentCaptor.forClass(PedidoInDto.class);
        verify(pedidos).fazerPedido(captor.capture(), eq("200.1.2.3"));
        assertThat(captor.getValue().cartao()).isEqualTo(new CartaoPedidoInDto(null, "JOAO SILVA", "4444444444444444", "12", "2030", "123", 2));
    }

    @Test
    void finalizarComCartaoSalvoDeveEnviarSoOIdDoCartao() throws Exception {
        // Arrange
        when(pedidos.fazerPedido(any(), any())).thenReturn(pedido(TipoPagamentoEnum.CREDIT_CARD, StatusEnum.AGUARDANDO_PAGAMENTO, StatusPagamentoEnum.CONFIRMADO));

        // Act
        mvc.perform(post("/web/conta/checkout").param("enderecoId", "3").param("freteServiceId", "2")
                        .param("tipoPagamento", "CREDIT_CARD").param("cartaoId", "5").param("parcelas", "1"))
                .andExpect(redirectedUrl("/web/conta/pedidos/10/pagamento"));

        // Assert
        ArgumentCaptor<PedidoInDto> captor = ArgumentCaptor.forClass(PedidoInDto.class);
        verify(pedidos).fazerPedido(captor.capture(), any());
        assertThat(captor.getValue().cartao()).isEqualTo(new CartaoPedidoInDto(5L, null, null, null, null, null, 1));
    }

    @Test
    void cartaoRecusadoDeveVoltarAoCheckoutComAMensagemSemLimparOCarrinhoNemExporOCartao() throws Exception {
        // Arrange
        when(pedidos.fazerPedido(any(), any())).thenThrow(new PagamentoRecusadoException("Pagamento recusado"));

        // Act
        MvcResult resultado = mvc.perform(post("/web/conta/checkout").param("enderecoId", "3").param("freteServiceId", "2")
                        .param("tipoPagamento", "CREDIT_CARD").param("titular", "JOAO SILVA").param("numero", "5184019740373151")
                        .param("mesValidade", "12").param("anoValidade", "2030").param("cvv", "987").param("parcelas", "1"))
                .andExpect(redirectedUrl("/web/conta/checkout?enderecoId=3"))
                .andExpect(flash().attribute("errorMessage", "Pagamento recusado"))
                .andReturn();

        // Assert
        verify(carrinho, never()).limparCarrinho();
        assertThat(resultado.getFlashMap().toString()).doesNotContain("5184019740373151", "987");
    }

    // ---- Pagamento ----

    @Test
    void pagamentoPixDeveMostrarOQrCodeEOCopiaECola() throws Exception {
        // Arrange
        when(pedidos.findById(10L)).thenReturn(pedido(TipoPagamentoEnum.PIX, StatusEnum.AGUARDANDO_PAGAMENTO, StatusPagamentoEnum.PENDENTE));
        when(pedidos.obterQrCodeCobrancaPix(10L)).thenReturn(new PixQrCodeOutDto(true, "iVBORw0KGgo=", "00020126pix", LocalDateTime.now().plusDays(1), "Pedido 10"));

        // Act & Assert
        mvc.perform(get("/web/conta/pedidos/10/pagamento"))
                .andExpect(status().isOk())
                .andExpect(view().name("conta/pagamento"))
                .andExpect(content().string(containsString("00020126pix")))
                .andExpect(content().string(containsString("data:image/png;base64,iVBORw0KGgo=")));
        verify(pedidos, never()).obterBoleto(any());
    }

    @Test
    void pagamentoBoletoDeveMostrarALinhaDigitavelEOPdf() throws Exception {
        // Arrange
        when(pedidos.findById(10L)).thenReturn(pedido(TipoPagamentoEnum.BOLETO, StatusEnum.AGUARDANDO_PAGAMENTO, StatusPagamentoEnum.PENDENTE));
        when(pedidos.obterBoleto(10L)).thenReturn(new BoletoOutDto("00190000090123456789", "00191234500000113", "https://asaas/b/pdf/1", LocalDate.of(2026, 11, 7)));

        // Act & Assert
        mvc.perform(get("/web/conta/pedidos/10/pagamento"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("00190000090123456789")))
                .andExpect(content().string(containsString("https://asaas/b/pdf/1")));
        verify(pedidos, never()).obterQrCodeCobrancaPix(any());
    }

    @Test
    void pagamentoCartaoDeveMostrarOStatusSemConsultarPixNemBoleto() throws Exception {
        // Arrange
        when(pedidos.findById(10L)).thenReturn(pedido(TipoPagamentoEnum.CREDIT_CARD, StatusEnum.AGUARDANDO_PAGAMENTO, StatusPagamentoEnum.CONFIRMADO));

        // Act & Assert
        mvc.perform(get("/web/conta/pedidos/10/pagamento"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("CONFIRMADO")))
                .andExpect(content().string(not(containsString("data:image/png;base64"))));
        verify(pedidos, never()).obterQrCodeCobrancaPix(any());
        verify(pedidos, never()).obterBoleto(any());
    }


    // ---- Meus pedidos, cancelamento e devolução ----

    private DevolucaoOutDto devolucao(StatusDevolucaoEnum status) {
        return new DevolucaoOutDto(4L, 10L, 1L, "ARREPENDIMENTO", "Desisti da compra", null,
                List.of(new ItemDevolucaoOutDto(1L, 31L, 7L, "One Piece Vol. 1", 1, new BigDecimal("45.90"))),
                new BigDecimal("45.90"), null, status, LocalDate.now(), null, null, null, null, null, null, null, null, null);
    }

    @Test
    void meusPedidosDeveListarOsPedidosDoCliente() throws Exception {
        when(pedidos.findAllByCliente(0, 10)).thenReturn(new Page<>(1, 0,
                List.of(pedido(TipoPagamentoEnum.PIX, StatusEnum.AGUARDANDO_PAGAMENTO, StatusPagamentoEnum.PENDENTE))));

        mvc.perform(get("/web/conta/pedidos"))
                .andExpect(status().isOk())
                .andExpect(view().name("conta/pedidos"))
                .andExpect(content().string(containsString("/web/conta/pedidos/10")));
    }

    private PedidoOutDto pedidoComCupom() {
        return new PedidoOutDto(10L, LocalDate.now(), null, null, null, new BigDecimal("98.82"), new BigDecimal("21.20"),
                StatusEnum.AGUARDANDO_PAGAMENTO, List.of(new ItemProdutoOutDto(manga, 2, new BigDecimal("45.90"), 31L,
                new BigDecimal("9.18"))), "Cliente", "Praça da Sé, 45", null, null, null, null, null, null,
                TipoPagamentoEnum.PIX, null, "pay_1", null, StatusPagamentoEnum.PENDENTE,
                "NATAL10", new BigDecimal("9.18"), new BigDecimal("5.00"));
    }

    @Test
    void detalheDoPedidoComCupomMostraODesconto() throws Exception {
        when(pedidos.findById(10L)).thenReturn(pedidoComCupom());
        when(pedidos.listarEstornos(10L)).thenReturn(List.of());
        when(devolucoes.findAllByPedidoId(10L)).thenReturn(List.of());

        String pagina = mvc.perform(get("/web/conta/pedidos/10"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertThat(pagina).contains("Desconto (cupom NATAL10)").contains("- R$ 14,18");
    }

    @Test
    void detalheDoPedidoSemCupomNaoMostraDesconto() throws Exception {
        when(pedidos.findById(10L)).thenReturn(pedido(TipoPagamentoEnum.PIX, StatusEnum.AGUARDANDO_PAGAMENTO, StatusPagamentoEnum.PENDENTE));
        when(pedidos.listarEstornos(10L)).thenReturn(List.of());
        when(devolucoes.findAllByPedidoId(10L)).thenReturn(List.of());

        String pagina = mvc.perform(get("/web/conta/pedidos/10"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertThat(pagina).doesNotContain("Desconto (cupom");
    }

    @Test
    void detalheDoPedidoDeveMostrarPagamentoEstornosEDevolucoes() throws Exception {
        // Arrange
        when(pedidos.findById(10L)).thenReturn(pedido(TipoPagamentoEnum.BOLETO, StatusEnum.CANCELADO, StatusPagamentoEnum.RECEBIDO));
        when(pedidos.listarEstornos(10L)).thenReturn(List.of(new br.com.fiap.rei_dos_piratas.interfaces.dto.pagamento.EstornoOutDto(
                5L, OrigemEstornoEnum.CANCELAMENTO, null, new BigDecimal("113.00"), StatusEstornoEnum.AGUARDANDO_CLIENTE,
                "https://asaas/refund/abc", LocalDateTime.now(), null)));
        when(devolucoes.findAllByPedidoId(10L)).thenReturn(List.of());

        // Act & Assert
        mvc.perform(get("/web/conta/pedidos/10"))
                .andExpect(status().isOk())
                .andExpect(view().name("conta/pedido-detalhes"))
                .andExpect(content().string(containsString("AGUARDANDO_CLIENTE")))
                .andExpect(content().string(containsString("https://asaas/refund/abc")));
    }

    @Test
    void pedidoAindaNaoEnviadoDeveOferecerCancelamentoESemDevolucao() throws Exception {
        when(pedidos.findById(10L)).thenReturn(pedido(TipoPagamentoEnum.PIX, StatusEnum.PREPARANDO_ENVIO, StatusPagamentoEnum.RECEBIDO));

        mvc.perform(get("/web/conta/pedidos/10"))
                .andExpect(content().string(containsString("/web/conta/pedidos/10/cancelar")))
                .andExpect(content().string(not(containsString("/web/conta/pedidos/10/devolucao"))));
    }

    @Test
    void pedidoEntregueSemDevolucaoAtivaDeveOferecerDevolucao() throws Exception {
        when(pedidos.findById(10L)).thenReturn(pedido(TipoPagamentoEnum.PIX, StatusEnum.ENTREGUE, StatusPagamentoEnum.RECEBIDO));

        mvc.perform(get("/web/conta/pedidos/10"))
                .andExpect(content().string(containsString("/web/conta/pedidos/10/devolucao")))
                .andExpect(content().string(not(containsString("/web/conta/pedidos/10/cancelar"))));
    }

    @Test
    void cancelarDeveDelegarEVoltarAoDetalhe() throws Exception {
        mvc.perform(post("/web/conta/pedidos/10/cancelar"))
                .andExpect(redirectedUrl("/web/conta/pedidos/10"))
                .andExpect(flash().attributeExists("successMessage"));

        verify(pedidos).cancelarPedido(10L);
    }

    @Test
    void cancelarPedidoJaEnviadoDeveMostrarAMensagem() throws Exception {
        when(pedidos.cancelarPedido(10L)).thenThrow(new br.com.fiap.rei_dos_piratas.domain.exceptions.WrongStatusException(
                "O pedido já foi tramitado. Para fazer o cancelamento, deve ser solicitada uma devolução."));

        mvc.perform(post("/web/conta/pedidos/10/cancelar"))
                .andExpect(redirectedUrl("/web/conta/pedidos/10"))
                .andExpect(flash().attribute("errorMessage",
                        "O pedido já foi tramitado. Para fazer o cancelamento, deve ser solicitada uma devolução."));
    }

    @Test
    void formularioDeDevolucaoDeveListarMotivosEItensDoPedido() throws Exception {
        when(pedidos.findById(10L)).thenReturn(pedido(TipoPagamentoEnum.PIX, StatusEnum.ENTREGUE, StatusPagamentoEnum.RECEBIDO));
        when(devolucoes.listarMotivos()).thenReturn(List.of(new MotivoDevolucaoOutDto(1L, "ARREPENDIMENTO", "Desisti da compra", true)));

        mvc.perform(get("/web/conta/pedidos/10/devolucao"))
                .andExpect(status().isOk())
                .andExpect(view().name("conta/devolucao-form"))
                .andExpect(content().string(containsString("Desisti da compra")))
                .andExpect(content().string(containsString("value=\"31\"")));
    }

    @Test
    void solicitarDevolucaoDeveEnviarSoOsItensComQuantidade() throws Exception {
        // Arrange
        when(devolucoes.solicitarDevolucao(any())).thenReturn(devolucao(StatusDevolucaoEnum.EM_ANALISE));

        // Act
        mvc.perform(post("/web/conta/pedidos/10/devolucao").param("motivoId", "1").param("descricao", "Veio amassado")
                        .param("itemPedidoId", "31", "32").param("quantidade", "1", "0"))
                .andExpect(redirectedUrl("/web/conta/pedidos/10"))
                .andExpect(flash().attributeExists("successMessage"));

        // Assert
        verify(devolucoes).solicitarDevolucao(new DevolucaoInDto(10L, 1L, "Veio amassado", List.of(new ItemDevolucaoInDto(31L, 1))));
    }

    @Test
    void solicitarDevolucaoSemItensNaoDeveChamarOServico() throws Exception {
        mvc.perform(post("/web/conta/pedidos/10/devolucao").param("motivoId", "1")
                        .param("itemPedidoId", "31").param("quantidade", "0"))
                .andExpect(redirectedUrl("/web/conta/pedidos/10/devolucao"))
                .andExpect(flash().attributeExists("errorMessage"));

        verifyNoInteractions(devolucoes);
    }

    @Test
    void devolucaoRecusadaPelaRegraDeveVoltarAoFormularioComAMensagem() throws Exception {
        when(devolucoes.solicitarDevolucao(any())).thenThrow(new br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException(
                "Não é possível solicitar novas devoluções se há uma devolução ativa"));

        mvc.perform(post("/web/conta/pedidos/10/devolucao").param("motivoId", "1")
                        .param("itemPedidoId", "31").param("quantidade", "1"))
                .andExpect(redirectedUrl("/web/conta/pedidos/10/devolucao"))
                .andExpect(flash().attribute("errorMessage", "Não é possível solicitar novas devoluções se há uma devolução ativa"));
    }

    private static org.hamcrest.Matcher<java.util.Collection<?>> hasSize(int tamanho) {
        return org.hamcrest.Matchers.hasSize(tamanho);
    }

    // ---- Consulta de CEP do formulário de endereço ----

    @Test
    void consultaDeCepDevolveOEnderecoOficialEmJson() throws Exception {
        when(enderecos.consultarCep("01001000")).thenReturn(new br.com.fiap.rei_dos_piratas.interfaces.dto.endereco.CepOutDto(
                "01001000", "Praça da Sé", "Sé", "São Paulo", "São Paulo", "SP", false));

        mvc.perform(get("/web/conta/cep/01001000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.logradouro").value("Praça da Sé"))
                .andExpect(jsonPath("$.estado_sigla").value("SP"))
                .andExpect(jsonPath("$.geral").value(false));
    }

    @Test
    void consultaDeCepInexistenteResponde400ComAMensagem() throws Exception {
        when(enderecos.consultarCep("99999999")).thenThrow(
                new br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException("CEP não encontrado. Confira os números informados."));

        mvc.perform(get("/web/conta/cep/99999999"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("CEP não encontrado. Confira os números informados."));
    }

    // ---- Formulários do checkout: CEP, cartão e bandeira ----

    private String paginaDoCheckoutComFrete() throws Exception {
        when(enderecos.findById(3L)).thenReturn(casa);
        when(frete.calcularFreteProdutos(any())).thenReturn(List.of(new OpcaoFreteOutDto(2L, "SEDEX", new BigDecimal("21.20"),
                new BigDecimal("21.20"), BigDecimal.ZERO, "R$", 3, new OpcaoFreteOutDto.Company(1L, "Correios", null))));
        return mvc.perform(get("/web/conta/checkout").param("enderecoId", "3"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    @Test
    void checkoutCarregaOScriptDoCheckout() throws Exception {
        assertThat(paginaDoCheckoutComFrete()).contains("/assets/checkout.js");
    }

    @Test
    void formularioDeEnderecoUsaAConsultaDeCepComCamposOficiaisSomenteLeitura() throws Exception {
        String pagina = paginaDoCheckoutComFrete();

        assertThat(pagina).contains("data-cep-form", "data-cep-mensagem");
        assertThat(pagina).containsPattern("<input[^>]*name=\"logradouro\"[^>]*readonly");
        assertThat(pagina).containsPattern("<input[^>]*name=\"estadoSigla\"[^>]*readonly");
    }

    @Test
    void blocoDoCartaoComecaOcultoEDesabilitadoAteEscolherCartao() throws Exception {
        String pagina = paginaDoCheckoutComFrete();

        assertThat(pagina).contains("data-pagamento-form");
        assertThat(pagina).containsPattern("<fieldset[^>]*data-cartao[^>]*hidden[^>]*disabled|<fieldset[^>]*data-cartao[^>]*disabled[^>]*hidden");
    }

    @Test
    void cartaoSalvoMostraAImagemDaBandeira() throws Exception {
        String pagina = paginaDoCheckoutComFrete();

        assertThat(pagina).contains("src=\"/assets/bandeiras/visa.svg\"", "final 1234");
    }

    @Test
    void cartaoSalvoDeBandeiraSemImagemUsaAImagemGenerica() throws Exception {
        when(cartoes.listarCartoesDoClienteAtual()).thenReturn(List.of(new CartaoClienteOutDto(6L, "DISCOVER", "9876", LocalDateTime.now())));

        assertThat(paginaDoCheckoutComFrete()).contains("src=\"/assets/bandeiras/desconhecida.svg\"");
    }

    // ---- nota fiscal ----

    private br.com.fiap.rei_dos_piratas.interfaces.dto.fiscal.NotaFiscalOutDto nota(br.com.fiap.rei_dos_piratas.domain.Enum.StatusNotaFiscalEnum status) {
        return new br.com.fiap.rei_dos_piratas.interfaces.dto.fiscal.NotaFiscalOutDto(status, 123, 1, "35261145920661000173550010000001231000001234", null, null, true);
    }

    @Test
    void pedidoComNotaAutorizadaOfereceODanfe() throws Exception {
        when(pedidos.findById(10L)).thenReturn(pedido(TipoPagamentoEnum.PIX, StatusEnum.PREPARANDO_ENVIO, StatusPagamentoEnum.RECEBIDO));
        when(pedidos.findNotaFiscal(10L)).thenReturn(nota(br.com.fiap.rei_dos_piratas.domain.Enum.StatusNotaFiscalEnum.AUTORIZADA));

        mvc.perform(get("/web/conta/pedidos/10"))
                .andExpect(content().string(containsString("/web/conta/pedidos/10/nota-fiscal/danfe")));
    }

    @Test
    void pedidoComNotaEmProcessamentoNaoOfereceODanfe() throws Exception {
        when(pedidos.findById(10L)).thenReturn(pedido(TipoPagamentoEnum.PIX, StatusEnum.PREPARANDO_ENVIO, StatusPagamentoEnum.RECEBIDO));
        when(pedidos.findNotaFiscal(10L)).thenReturn(nota(br.com.fiap.rei_dos_piratas.domain.Enum.StatusNotaFiscalEnum.PROCESSANDO));

        mvc.perform(get("/web/conta/pedidos/10"))
                .andExpect(content().string(not(containsString("/web/conta/pedidos/10/nota-fiscal/danfe"))));
    }

    @Test
    void danfeDeveSerBaixadoComoPdf() throws Exception {
        byte[] pdf = {37, 80, 68, 70};
        when(pedidos.baixarDanfe(10L)).thenReturn(pdf);

        mvc.perform(get("/web/conta/pedidos/10/nota-fiscal/danfe"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/pdf"))
                .andExpect(header().string("Content-Disposition", containsString("danfe-pedido-10.pdf")))
                .andExpect(content().bytes(pdf));
    }

    @Test
    void falhaAoBaixarODanfeVoltaAoDetalheComAMensagem() throws Exception {
        when(pedidos.baixarDanfe(10L)).thenThrow(new br.com.fiap.rei_dos_piratas.domain.exceptions.NotaFiscalSemRespostaException(
                "O emissor de nota fiscal não respondeu."));

        mvc.perform(get("/web/conta/pedidos/10/nota-fiscal/danfe"))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", "/web/conta/pedidos/10"))
                .andExpect(flash().attribute("errorMessage", "O emissor de nota fiscal não respondeu."));
    }

    // ---- Quantidade no carrinho (+ / - / campo) ----

    @Test
    void carrinhoDeveMostrarOsControlesDeQuantidade() throws Exception {
        mvc.perform(get("/web/conta/carrinho"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("action=\"/web/conta/carrinho/quantidade\"")))
                .andExpect(content().string(matchesPattern("(?s).*name=\"ajuste\"[^>]*value=\"-1\".*")))
                .andExpect(content().string(matchesPattern("(?s).*name=\"ajuste\"[^>]*value=\"1\".*")))
                .andExpect(content().string(matchesPattern("(?s).*name=\"quantidade\"[^>]*value=\"2\".*")))
                .andExpect(content().string(containsString("/assets/carrinho.js")))
                .andExpect(content().string(not(containsString("/web/conta/carrinho/remover"))));
    }

    @Test
    void botaoMaisFicaDesativadoNoLimiteDoEstoque() throws Exception {
        when(carrinho.visualizarCarrinho()).thenReturn(new CarrinhoOutDto(1L, List.of(new ItemProdutoOutDto(manga, 10))));

        mvc.perform(get("/web/conta/carrinho"))
                .andExpect(content().string(matchesPattern("(?s).*data-aumentar[^>]*disabled.*")))
                .andExpect(content().string(not(matchesPattern("(?s).*data-diminuir[^>]*disabled.*"))));
    }

    @Test
    void botaoMenosFicaDesativadoComUmaUnidade() throws Exception {
        when(carrinho.visualizarCarrinho()).thenReturn(new CarrinhoOutDto(1L, List.of(new ItemProdutoOutDto(manga, 1))));

        mvc.perform(get("/web/conta/carrinho"))
                .andExpect(content().string(matchesPattern("(?s).*data-diminuir[^>]*disabled.*")))
                .andExpect(content().string(not(matchesPattern("(?s).*data-aumentar[^>]*disabled.*"))));
    }

    @Test
    void definirQuantidadePeloCampoDeveDelegarComAQuantidadeDigitada() throws Exception {
        mvc.perform(post("/web/conta/carrinho/quantidade").param("produtoId", "7").param("quantidade", "4"))
                .andExpect(redirectedUrl("/web/conta/carrinho"))
                .andExpect(flash().attribute("successMessage", "Quantidade atualizada."));

        verify(carrinho).alterarQuantidade(new QuantidadeCarrinhoInDto(7L, 4));
    }

    @Test
    void botaoMaisDeveSomarUmAQuantidadeAtual() throws Exception {
        mvc.perform(post("/web/conta/carrinho/quantidade").param("produtoId", "7").param("quantidade", "2")
                        .param("ajuste", "1"))
                .andExpect(redirectedUrl("/web/conta/carrinho"));

        verify(carrinho).alterarQuantidade(new QuantidadeCarrinhoInDto(7L, 3));
    }

    @Test
    void botaoMenosDeveTirarUmDaQuantidadeAtual() throws Exception {
        mvc.perform(post("/web/conta/carrinho/quantidade").param("produtoId", "7").param("quantidade", "2")
                        .param("ajuste", "-1"))
                .andExpect(redirectedUrl("/web/conta/carrinho"));

        verify(carrinho).alterarQuantidade(new QuantidadeCarrinhoInDto(7L, 1));
    }

    @Test
    void removerItemDeveMandarQuantidadeZero() throws Exception {
        mvc.perform(post("/web/conta/carrinho/quantidade").param("produtoId", "7").param("quantidade", "0"))
                .andExpect(redirectedUrl("/web/conta/carrinho"))
                .andExpect(flash().attribute("successMessage", "Produto removido do carrinho."));

        verify(carrinho).alterarQuantidade(new QuantidadeCarrinhoInDto(7L, 0));
    }

    @Test
    void quantidadeNegativaNaoChegaAoServico() throws Exception {
        mvc.perform(post("/web/conta/carrinho/quantidade").param("produtoId", "7").param("quantidade", "-3"))
                .andExpect(redirectedUrl("/web/conta/carrinho"))
                .andExpect(flash().attributeExists("errorMessage"));

        verify(carrinho, never()).alterarQuantidade(any());
    }

    @Test
    void quantidadeAcimaDoEstoqueDeveMostrarOErroNoCarrinho() throws Exception {
        when(carrinho.alterarQuantidade(any())).thenThrow(new EstoqueInsuficienteException("Estoque insuficiente!"));

        mvc.perform(post("/web/conta/carrinho/quantidade").param("produtoId", "7").param("quantidade", "2")
                        .param("ajuste", "1"))
                .andExpect(redirectedUrl("/web/conta/carrinho"))
                .andExpect(flash().attribute("errorMessage", "Estoque insuficiente!"));
    }
}
