package br.com.fiap.rei_dos_piratas.infrastructure.api_rest;

import br.com.fiap.rei_dos_piratas.domain.Enum.CategoriaEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.CondicaoEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.StatusEnum;
import br.com.fiap.rei_dos_piratas.domain.entity.Cidade;
import br.com.fiap.rei_dos_piratas.domain.entity.Endereco;
import br.com.fiap.rei_dos_piratas.domain.entity.Estado;
import br.com.fiap.rei_dos_piratas.domain.entity.Page;
import br.com.fiap.rei_dos_piratas.domain.Enum.TipoPagamentoEnum;
import br.com.fiap.rei_dos_piratas.domain.exceptions.PagamentoRecusadoException;
import br.com.fiap.rei_dos_piratas.interfaces.controller.PedidoController;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.CartaoPedidoInDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.ItemProdutoInDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.ItemProdutoOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.PedidoInDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.PedidoOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.ProdutoOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.exception.GlobalExceptionHandler;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Import(GlobalExceptionHandler.class)
@AutoConfigureMockMvc(addFilters = false)
@WebMvcTest(PedidoRestController.class)
class PedidoRestControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private PedidoController pedidoController;

    private Endereco criarEndereco() {
        Estado estado = new Estado(1L, "São Paulo", "SP");
        Cidade cidade = new Cidade(1L, "São Paulo", estado);
        return new Endereco(
                1L,
                12345,
                "12345678",
                "Avenida Paulista",
                "Bela Vista",
                true,
                cidade,
                "Brasil",
                "BR",
                null);
    }

    private static final Long FRETE_SERVICE_ID = 3L;

    @Test
    @WithMockUser(username = "jonas", roles = {"CLIENT"})
    void findAllByCliente() throws Exception {
        ProdutoOutDto produtoOut = new ProdutoOutDto(
                1L,
                "Produto Teste Número 01",
                "Descrição do produto teste número 01 com mais detalhes",
                "Jonas Oliveira",
                CategoriaEnum.AVENTURA,
                "http://exemplo.com/imagem.jpg",
                BigDecimal.valueOf(100),
                BigDecimal.valueOf(100),
                50,
                BigDecimal.valueOf(20),
                BigDecimal.valueOf(15),
                BigDecimal.valueOf(0.2),
                BigDecimal.valueOf(0.3),
                CondicaoEnum.NOVO);

        List<ItemProdutoOutDto> produtos = List.of(new ItemProdutoOutDto(produtoOut, 2));

        PedidoOutDto pedido = new PedidoOutDto(
                1L,
                LocalDate.now(),
                null,
                null,
                null,
                BigDecimal.valueOf(200),
                BigDecimal.valueOf(20),
                StatusEnum.AGUARDANDO_PAGAMENTO,
                produtos,
                null, null, null, null, null, null, null, null
        );

        Page<PedidoOutDto> pedidosPage = new Page<>(1, 0, List.of(pedido));

        when(this.pedidoController.findAllByCliente(0, 10)).thenReturn(pedidosPage);

        mockMvc.perform(get("/pedidos")
                        .param("pageNumber", "0")
                        .param("pageSize", "10")
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page_items", hasSize(1)))
                .andExpect(jsonPath("$.page_items[0].id", is(1)))
                .andExpect(jsonPath("$.page_items[0].valor_total", is(200)))
                .andExpect(jsonPath("$.page_items[0].valor_frete", is(20)))
                .andExpect(jsonPath("$.page_items[0].status", is("AGUARDANDO_PAGAMENTO")));
    }

    @Test
    void findById() throws Exception {
        ProdutoOutDto produtoOut = new ProdutoOutDto(
                1L,
                "Produto Teste Número 01",
                "Descrição do produto teste número 01 com mais detalhes",
                "Jonas Oliveira",
                CategoriaEnum.AVENTURA,
                "http://exemplo.com/imagem.jpg",
                BigDecimal.valueOf(100),
                BigDecimal.valueOf(100),
                50,
                BigDecimal.valueOf(20),
                BigDecimal.valueOf(15),
                BigDecimal.valueOf(0.2),
                BigDecimal.valueOf(0.3),
                CondicaoEnum.NOVO);

        List<ItemProdutoOutDto> produtos = new ArrayList<>();
        produtos.add(new ItemProdutoOutDto(produtoOut, 2));

        PedidoOutDto pedido = new PedidoOutDto(
                1L,
                LocalDate.now(),
                null,
                null,
                null,
                BigDecimal.valueOf(200),
                BigDecimal.valueOf(20),
                StatusEnum.AGUARDANDO_PAGAMENTO,
                produtos,
                null, null, null, null, null, null, null, null
        );

        when(this.pedidoController.findById(1L)).thenReturn(pedido);

        this.mockMvc.perform(get("/pedidos/{id}", 1L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(1)))
                .andExpect(jsonPath("$.valor_total", is(200)))
                .andExpect(jsonPath("$.valor_frete", is(20)))
                .andExpect(jsonPath("$.status", is("AGUARDANDO_PAGAMENTO")))
                .andExpect(jsonPath("$.produtos_adicionados", hasSize(1)));
    }

    @Test
    @WithMockUser(username = "jonas", roles = {"CLIENT"})
    void fazerPedido() throws Exception {
        List<ItemProdutoInDto> produtosIn = new ArrayList<>();
        produtosIn.add(new ItemProdutoInDto(1L, 2));

        PedidoInDto pedidoIn = new PedidoInDto(FRETE_SERVICE_ID, 1L, produtosIn, br.com.fiap.rei_dos_piratas.domain.Enum.TipoPagamentoEnum.PIX);

        ProdutoOutDto produtoOut = new ProdutoOutDto(
                1L,
                "Produto Teste Número 01",
                "Descrição do produto teste número 01",
                "Jonas Oliveira",
                CategoriaEnum.AVENTURA,
                "http://exemplo.com/imagem.jpg",
                BigDecimal.valueOf(100),
                BigDecimal.valueOf(100),
                3,
                BigDecimal.valueOf(20),
                BigDecimal.valueOf(15),
                BigDecimal.valueOf(0.2),
                BigDecimal.valueOf(0.3),
                CondicaoEnum.NOVO);

        List<ItemProdutoOutDto> produtosOut = new ArrayList<>();
        produtosOut.add(new ItemProdutoOutDto(produtoOut, 2));

        PedidoOutDto pedidoOut = new PedidoOutDto(
                1L,
                LocalDate.now(),
                null,
                null,
                null,
                BigDecimal.valueOf(200),
                BigDecimal.valueOf(21.19),
                StatusEnum.AGUARDANDO_PAGAMENTO,
                produtosOut,
                null, null, null, null, null, null, null, null
        );

        when(this.pedidoController.fazerPedido(any(PedidoInDto.class), any())).thenReturn(pedidoOut);

        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        mapper.setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE);
        String pedidoJson = mapper.writeValueAsString(pedidoIn);

        this.mockMvc.perform(post("/pedidos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(pedidoJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(1)))
                .andExpect(jsonPath("$.valor_total", is(200)))
                .andExpect(jsonPath("$.valor_frete", is(21.19)))
                .andExpect(jsonPath("$.status", is("AGUARDANDO_PAGAMENTO")));
    }

    @Test
    void cancelarPedido() throws Exception {
        ProdutoOutDto produtoOut = new ProdutoOutDto(
                1L,
                "Produto Teste Número 01",
                "Descrição do produto teste número 01",
                "Jonas Oliveira",
                CategoriaEnum.AVENTURA,
                "http://exemplo.com/imagem.jpg",
                BigDecimal.valueOf(100),
                BigDecimal.valueOf(100),
                3,
                BigDecimal.valueOf(20),
                BigDecimal.valueOf(15),
                BigDecimal.valueOf(0.2),
                BigDecimal.valueOf(0.3),
                CondicaoEnum.NOVO
        );

        List<ItemProdutoOutDto> produtos = new ArrayList<>();
        produtos.add(new ItemProdutoOutDto(produtoOut, 2));

        LocalDate hoje = LocalDate.now();

        PedidoOutDto pedido = new PedidoOutDto(
                1L,
                hoje,
                null,
                hoje,
                null,
                BigDecimal.valueOf(200),
                BigDecimal.valueOf(20),
                StatusEnum.CANCELADO,
                produtos,
                null, null, null, null, null, null, null, null
        );

        when(this.pedidoController.cancelarPedido(1L)).thenReturn(pedido);

        this.mockMvc.perform(put("/pedidos/cancelamento/{id}", 1L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(1)))
                .andExpect(jsonPath("$.status", is("CANCELADO")));
    }

    // ---- Pedido com cartão de crédito ----

    private String jsonPedido(PedidoInDto pedido) throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        mapper.setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE);
        return mapper.writeValueAsString(pedido);
    }

    private PedidoInDto pedidoComCartao(CartaoPedidoInDto cartao) {
        return new PedidoInDto(FRETE_SERVICE_ID, 1L, List.of(new ItemProdutoInDto(1L, 2)), TipoPagamentoEnum.CREDIT_CARD, cartao);
    }

    private final CartaoPedidoInDto cartaoNovo = new CartaoPedidoInDto(null, "JOAO SILVA", "4111111111111234", "12", "2030", "987", 1);

    @Test
    @WithMockUser(username = "jonas", roles = {"CLIENT"})
    void fazerPedido_CartaoRecusadoDeveRetornar422ComMotivo() throws Exception {
        when(this.pedidoController.fazerPedido(any(PedidoInDto.class), any()))
                .thenThrow(new PagamentoRecusadoException("Transação não autorizada"));

        this.mockMvc.perform(post("/pedidos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonPedido(pedidoComCartao(cartaoNovo))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message", is("Transação não autorizada")));
    }

    @Test
    @WithMockUser(username = "jonas", roles = {"CLIENT"})
    @org.junit.jupiter.api.DisplayName("Contrato com o app mobile: JSON do QR Code PIX")
    void obterQrCodePix_DeveManterOContratoJsonDoApp() throws Exception {
        when(this.pedidoController.obterQrCodeCobrancaPix(1L)).thenReturn(new br.com.fiap.rei_dos_piratas.interfaces.dto.pagamento.PixQrCodeOutDto(
                true, "iVBORw0KGgo=", "00020126580014br.gov.bcb.pix", java.time.LocalDateTime.of(2026, 11, 4, 10, 30, 0), "Pedido 1"));

        this.mockMvc.perform(get("/pedidos/{id}/pix-qrcode", 1L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.encoded_image", is("iVBORw0KGgo=")))
                .andExpect(jsonPath("$.payload", is("00020126580014br.gov.bcb.pix")))
                .andExpect(jsonPath("$.expiration_date", is("2026-11-04 10:30:00")))
                .andExpect(jsonPath("$.description", is("Pedido 1")));
    }

    @Test
    @WithMockUser(username = "jonas", roles = {"CLIENT"})
    void obterBoleto_DeveRetornar200ComOsDadosEmSnakeCase() throws Exception {
        when(this.pedidoController.obterBoleto(1L)).thenReturn(new br.com.fiap.rei_dos_piratas.interfaces.dto.pagamento.BoletoOutDto(
                "00190000090123456789012345678901234567890123", "00191234500000221190000001234567890123456789",
                "https://sandbox.asaas.com/b/pdf/pay_boleto", LocalDate.of(2026, 11, 2)));

        this.mockMvc.perform(get("/pedidos/{id}/boleto", 1L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.linha_digitavel", is("00190000090123456789012345678901234567890123")))
                .andExpect(jsonPath("$.codigo_barras", is("00191234500000221190000001234567890123456789")))
                .andExpect(jsonPath("$.url_boleto", is("https://sandbox.asaas.com/b/pdf/pay_boleto")))
                .andExpect(jsonPath("$.data_vencimento", is("2026-11-02")));
    }

    @Test
    @WithMockUser(username = "jonas", roles = {"CLIENT"})
    void obterBoleto_PedidoSemBoletoDeveRetornar400() throws Exception {
        when(this.pedidoController.obterBoleto(1L))
                .thenThrow(new br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException("O pedido não foi pago com boleto."));

        this.mockMvc.perform(get("/pedidos/{id}/boleto", 1L))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", is("O pedido não foi pago com boleto.")));
    }

    @Test
    @WithMockUser(username = "jonas", roles = {"CLIENT"})
    void fazerPedido_RecebeOCodigoDoCupomEmSnakeCase() throws Exception {
        this.mockMvc.perform(post("/pedidos")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"frete_service_id": 1, "endereco_entrega_id": 1, "tipo_pagamento": "PIX",
                         "produtos_adicionados": [{"produto_id": 1, "quantidade": 1}], "codigo_cupom": "NATAL10"}
                        """));

        org.mockito.ArgumentCaptor<PedidoInDto> captor = org.mockito.ArgumentCaptor.forClass(PedidoInDto.class);
        verify(this.pedidoController).fazerPedido(captor.capture(), any());
        org.assertj.core.api.Assertions.assertThat(captor.getValue().codigoCupom()).isEqualTo("NATAL10");
    }

    @Test
    @WithMockUser(username = "jonas", roles = {"CLIENT"})
    void simularPedido_DevolveOsValoresEmSnakeCase() throws Exception {
        when(this.pedidoController.simularPedido(any(PedidoInDto.class))).thenReturn(
                new br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.SimulacaoPedidoOutDto(new BigDecimal("200.00"),
                        new BigDecimal("20.00"), new BigDecimal("10.00"), new BigDecimal("5.00"),
                        new BigDecimal("205.00"), "NATAL"));

        this.mockMvc.perform(post("/pedidos/simulacao")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"frete_service_id": 1, "endereco_entrega_id": 1, "tipo_pagamento": "PIX",
                                 "produtos_adicionados": [{"produto_id": 1, "quantidade": 1}], "codigo_cupom": "NATAL"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.subtotal", is(200.00)))
                .andExpect(jsonPath("$.valor_frete", is(20.00)))
                .andExpect(jsonPath("$.desconto_itens", is(10.00)))
                .andExpect(jsonPath("$.desconto_frete", is(5.00)))
                .andExpect(jsonPath("$.valor_total", is(205.00)))
                .andExpect(jsonPath("$.codigo_cupom", is("NATAL")));
        verify(this.pedidoController, never()).fazerPedido(any(), any());
    }

    @Test
    void findById_TrazCupomEDescontosEmSnakeCase() throws Exception {
        ProdutoOutDto produtoOut = new ProdutoOutDto(1L, "Produto Teste Número 01",
                "Descrição do produto teste número 01 com mais detalhes", "Jonas Oliveira", CategoriaEnum.AVENTURA,
                "http://exemplo.com/imagem.jpg", BigDecimal.valueOf(100), BigDecimal.valueOf(100), 50,
                BigDecimal.valueOf(20), BigDecimal.valueOf(15), BigDecimal.valueOf(0.2), BigDecimal.valueOf(0.3),
                CondicaoEnum.NOVO);
        PedidoOutDto pedido = new PedidoOutDto(1L, LocalDate.now(), null, null, null, new BigDecimal("185.00"),
                new BigDecimal("20.00"), StatusEnum.AGUARDANDO_PAGAMENTO,
                List.of(new ItemProdutoOutDto(produtoOut, 2, BigDecimal.valueOf(100), 31L, new BigDecimal("20.00"))),
                null, null, null, null, null, null, null, null, null, null, null, null, null,
                "NATAL", new BigDecimal("20.00"), new BigDecimal("15.00"));
        when(this.pedidoController.findById(1L)).thenReturn(pedido);

        this.mockMvc.perform(get("/pedidos/{id}", 1L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.codigo_cupom", is("NATAL")))
                .andExpect(jsonPath("$.desconto_itens", is(20.00)))
                .andExpect(jsonPath("$.desconto_frete", is(15.00)))
                .andExpect(jsonPath("$.produtos_adicionados[0].valor_desconto", is(20.00)));
    }

    @Test
    @WithMockUser(username = "jonas", roles = {"CLIENT"})
    void fazerPedido_DeveRepassarOPrimeiroIpDoXForwardedFor() throws Exception {
        // Atrás do load balancer, o IP do comprador é o primeiro da lista
        this.mockMvc.perform(post("/pedidos")
                .header("X-Forwarded-For", "200.1.2.3, 10.0.0.1")
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonPedido(pedidoComCartao(cartaoNovo))));

        verify(this.pedidoController).fazerPedido(any(PedidoInDto.class), eq("200.1.2.3"));
    }

    @Test
    @WithMockUser(username = "jonas", roles = {"CLIENT"})
    void fazerPedido_SemXForwardedForDeveRepassarOIpDaConexao() throws Exception {
        this.mockMvc.perform(post("/pedidos")
                .with(request -> {
                    request.setRemoteAddr("200.9.9.9");
                    return request;
                })
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonPedido(pedidoComCartao(cartaoNovo))));

        verify(this.pedidoController).fazerPedido(any(PedidoInDto.class), eq("200.9.9.9"));
    }

    @Test
    @WithMockUser(username = "jonas", roles = {"CLIENT"})
    void listarEstornos_DeveRetornarOsEstornosEmSnakeCaseSemOMotivoDeFalha() throws Exception {
        when(this.pedidoController.listarEstornos(1L)).thenReturn(java.util.List.of(new br.com.fiap.rei_dos_piratas.interfaces.dto.pagamento.EstornoOutDto(
                5L, br.com.fiap.rei_dos_piratas.domain.Enum.OrigemEstornoEnum.DEVOLUCAO, 7L, new java.math.BigDecimal("45.90"),
                br.com.fiap.rei_dos_piratas.domain.Enum.StatusEstornoEnum.AGUARDANDO_CLIENTE, "https://asaas/refund/abc",
                java.time.LocalDateTime.of(2026, 11, 4, 10, 0), null)));

        this.mockMvc.perform(get("/pedidos/{id}/estornos", 1L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id", is(5)))
                .andExpect(jsonPath("$[0].origem", is("DEVOLUCAO")))
                .andExpect(jsonPath("$[0].devolucao_id", is(7)))
                .andExpect(jsonPath("$[0].valor", is(45.90)))
                .andExpect(jsonPath("$[0].status", is("AGUARDANDO_CLIENTE")))
                .andExpect(jsonPath("$[0].url_estorno_boleto", is("https://asaas/refund/abc")))
                .andExpect(jsonPath("$[0].motivo_falha").doesNotExist());
    }

    @Test
    @WithMockUser(username = "jonas", roles = {"CLIENT"})
    void baixarDanfe_DeveDevolverOPdfComoAnexo() throws Exception {
        byte[] pdf = {37, 80, 68, 70};
        when(this.pedidoController.baixarDanfe(1L)).thenReturn(pdf);

        this.mockMvc.perform(get("/pedidos/{id}/nota-fiscal/danfe", 1L))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/pdf"))
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("danfe-pedido-1.pdf")))
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")))
                .andExpect(content().bytes(pdf));
    }

    @Test
    @WithMockUser(username = "jonas", roles = {"CLIENT"})
    void baixarDanfe_AntesDaAutorizacaoDeveRetornar400ComAMensagem() throws Exception {
        when(this.pedidoController.baixarDanfe(1L)).thenThrow(new br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException(
                "O DANFE fica disponível depois que a nota fiscal é autorizada."));

        this.mockMvc.perform(get("/pedidos/{id}/nota-fiscal/danfe", 1L))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", is("O DANFE fica disponível depois que a nota fiscal é autorizada.")));
    }
}
