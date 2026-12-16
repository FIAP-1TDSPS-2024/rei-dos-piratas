package br.com.fiap.rei_dos_piratas.infrastructure.mvc;

import br.com.fiap.rei_dos_piratas.domain.Enum.*;
import br.com.fiap.rei_dos_piratas.domain.exceptions.WrongStatusException;
import br.com.fiap.rei_dos_piratas.interfaces.controller.PedidoController;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.PedidoOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.pagamento.EstornoOutDto;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Detalhe do pedido no painel do funcionário: pagamento, estornos e cancelamento. */
@WebMvcTest(PedidoMvcController.class)
@AutoConfigureMockMvc(addFilters = false)
@WithMockUser(roles = {"PEDIDO_WRITE"})
class PedidoMvcControllerTest {

    @Autowired MockMvc mvc;
    @MockBean PedidoController pedidos;

    private PedidoOutDto pedido(StatusEnum status) {
        return new PedidoOutDto(10L, LocalDate.now(), null, null, null, new BigDecimal("113.00"), new BigDecimal("21.20"),
                status, List.of(), "Cliente", "Praça da Sé, 45", null, null, null, null, null, null,
                TipoPagamentoEnum.PIX, null, "pay_1", null, StatusPagamentoEnum.RECEBIDO);
    }

    @Test
    void detalheDoPedidoComCupomMostraOCupomEODesconto() throws Exception {
        when(pedidos.findById(10L)).thenReturn(new PedidoOutDto(10L, LocalDate.now(), null, null, null,
                new BigDecimal("98.82"), new BigDecimal("21.20"), StatusEnum.PREPARANDO_ENVIO, List.of(), "Cliente",
                "Praça da Sé, 45", null, null, null, null, null, null, TipoPagamentoEnum.PIX, null, "pay_1", null,
                StatusPagamentoEnum.RECEBIDO, "NATAL10", new BigDecimal("9.18"), new BigDecimal("5.00")));
        when(pedidos.listarEstornos(10L)).thenReturn(List.of());

        mvc.perform(get("/web/pedidos/10"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Desconto (cupom NATAL10)")))
                .andExpect(content().string(containsString("- R$ 14,18")));
    }

    @Test
    void detalheDoPedidoSemCupomNaoMostraDesconto() throws Exception {
        when(pedidos.findById(10L)).thenReturn(pedido(StatusEnum.PREPARANDO_ENVIO));
        when(pedidos.listarEstornos(10L)).thenReturn(List.of());

        mvc.perform(get("/web/pedidos/10"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("Desconto (cupom"))));
    }

    @Test
    void detalheDeveMostrarOStatusDoPagamentoEOsEstornos() throws Exception {
        when(pedidos.findById(10L)).thenReturn(pedido(StatusEnum.CANCELADO));
        when(pedidos.listarEstornos(10L)).thenReturn(List.of(new EstornoOutDto(5L, OrigemEstornoEnum.CANCELAMENTO, null,
                new BigDecimal("113.00"), StatusEstornoEnum.FALHOU, null, LocalDateTime.now(), null)));

        mvc.perform(get("/web/pedidos/10"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("RECEBIDO")))
                .andExpect(content().string(containsString("FALHOU")));
    }

    @Test
    void detalheDePedidoAindaNaoEnviadoDeveOferecerCancelamento() throws Exception {
        when(pedidos.findById(10L)).thenReturn(pedido(StatusEnum.PREPARANDO_ENVIO));

        mvc.perform(get("/web/pedidos/10"))
                .andExpect(content().string(containsString("/web/pedidos/10/cancelar")));
    }

    @Test
    void cancelarDeveDelegarEVoltarAoDetalhe() throws Exception {
        mvc.perform(post("/web/pedidos/10/cancelar"))
                .andExpect(redirectedUrl("/web/pedidos/10"))
                .andExpect(flash().attributeExists("successMessage"));

        verify(pedidos).cancelarPedido(10L);
    }

    @Test
    void cancelarPedidoJaEnviadoDeveMostrarAMensagem() throws Exception {
        when(pedidos.cancelarPedido(10L)).thenThrow(new WrongStatusException("O pedido já foi entregue"));

        mvc.perform(post("/web/pedidos/10/cancelar"))
                .andExpect(redirectedUrl("/web/pedidos/10"))
                .andExpect(flash().attribute("errorMessage", "O pedido já foi entregue"));
    }

    @Test
    void organizarPedidoSemNotaAutorizadaDeveMostrarAMensagem() throws Exception {
        String mensagem = "Pedido(s) sem nota fiscal autorizada: [10]. Consulte a situação da nota antes de organizar o envio.";
        when(pedidos.organizarPedidosParaEnvio(List.of(10L)))
                .thenThrow(new br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException(mensagem));

        mvc.perform(post("/web/pedidos/organizar").param("pedidosSelecionados", "10"))
                .andExpect(redirectedUrl("/web/pedidos/organizar"))
                .andExpect(flash().attribute("errorMessage", mensagem));
    }

    // ---- nota fiscal ----

    @Test
    void detalheDeveMostrarASituacaoDaNotaFiscalEOBotaoDeConsulta() throws Exception {
        when(pedidos.findById(10L)).thenReturn(pedido(StatusEnum.PREPARANDO_ENVIO));
        when(pedidos.findNotaFiscal(10L)).thenReturn(new br.com.fiap.rei_dos_piratas.interfaces.dto.fiscal.NotaFiscalOutDto(
                br.com.fiap.rei_dos_piratas.domain.Enum.StatusNotaFiscalEnum.PROCESSANDO, null, null, null, null, null, false));

        mvc.perform(get("/web/pedidos/10"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("PROCESSANDO")))
                .andExpect(content().string(containsString("/web/pedidos/10/nota-fiscal/consultar")));
    }

    @Test
    void detalheDeveMostrarOMotivoDaRejeicaoSemBotaoDeConsulta() throws Exception {
        when(pedidos.findById(10L)).thenReturn(pedido(StatusEnum.PREPARANDO_ENVIO));
        when(pedidos.findNotaFiscal(10L)).thenReturn(new br.com.fiap.rei_dos_piratas.interfaces.dto.fiscal.NotaFiscalOutDto(
                br.com.fiap.rei_dos_piratas.domain.Enum.StatusNotaFiscalEnum.REJEITADA, null, null, null, "778", "NCM inexistente", false));

        mvc.perform(get("/web/pedidos/10"))
                .andExpect(content().string(containsString("NCM inexistente")))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("/web/pedidos/10/nota-fiscal/consultar"))));
    }

    @Test
    void consultarNotaFiscalDeveDelegarEVoltarAoDetalheComOStatus() throws Exception {
        when(pedidos.atualizarNotaFiscal(10L)).thenReturn(new br.com.fiap.rei_dos_piratas.interfaces.dto.fiscal.NotaFiscalOutDto(
                br.com.fiap.rei_dos_piratas.domain.Enum.StatusNotaFiscalEnum.AUTORIZADA, 123, 1, "3526", null, null, true));

        mvc.perform(post("/web/pedidos/10/nota-fiscal/consultar"))
                .andExpect(redirectedUrl("/web/pedidos/10"))
                .andExpect(flash().attribute("successMessage", containsString("AUTORIZADA")));
    }

    @Test
    void consultarNotaFiscalComFalhaDoEmissorDeveMostrarAMensagem() throws Exception {
        when(pedidos.atualizarNotaFiscal(10L)).thenThrow(
                new br.com.fiap.rei_dos_piratas.domain.exceptions.NotaFiscalSemRespostaException("O emissor de nota fiscal não respondeu."));

        mvc.perform(post("/web/pedidos/10/nota-fiscal/consultar"))
                .andExpect(redirectedUrl("/web/pedidos/10"))
                .andExpect(flash().attribute("errorMessage", "O emissor de nota fiscal não respondeu."));
    }

    // ---- notas a cancelar ----

    @Test
    void painelDeveDestacarPedidosCanceladosComNotaAutorizada() throws Exception {
        when(pedidos.findAllByStatus(anyInt(), anyInt(), any())).thenReturn(new br.com.fiap.rei_dos_piratas.domain.entity.Page<>(1, 0, List.of()));
        when(pedidos.listarPedidosComNotaACancelar()).thenReturn(List.of(pedido(StatusEnum.CANCELADO)));

        mvc.perform(get("/web/pedidos"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("nota fiscal autorizada")))
                .andExpect(content().string(containsString("/web/pedidos/10")));
    }

    @Test
    void detalheDePedidoCanceladoComNotaAutorizadaOfereceNovaTentativa() throws Exception {
        when(pedidos.findById(10L)).thenReturn(pedido(StatusEnum.CANCELADO));
        when(pedidos.findNotaFiscal(10L)).thenReturn(new br.com.fiap.rei_dos_piratas.interfaces.dto.fiscal.NotaFiscalOutDto(
                br.com.fiap.rei_dos_piratas.domain.Enum.StatusNotaFiscalEnum.AUTORIZADA, 123, 1, "3526", null, null, true));

        mvc.perform(get("/web/pedidos/10"))
                .andExpect(content().string(containsString("/web/pedidos/10/nota-fiscal/cancelar")));
    }

    @Test
    void detalheDePedidoAtivoComNotaAutorizadaNaoOfereceCancelarANota() throws Exception {
        when(pedidos.findById(10L)).thenReturn(pedido(StatusEnum.PREPARANDO_ENVIO));
        when(pedidos.findNotaFiscal(10L)).thenReturn(new br.com.fiap.rei_dos_piratas.interfaces.dto.fiscal.NotaFiscalOutDto(
                br.com.fiap.rei_dos_piratas.domain.Enum.StatusNotaFiscalEnum.AUTORIZADA, 123, 1, "3526", null, null, true));

        mvc.perform(get("/web/pedidos/10"))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("/web/pedidos/10/nota-fiscal/cancelar"))));
    }

    @Test
    void cancelarNotaFiscalDeveDelegarEVoltarAoDetalhe() throws Exception {
        when(pedidos.cancelarNotaFiscal(10L)).thenReturn(new br.com.fiap.rei_dos_piratas.interfaces.dto.fiscal.NotaFiscalOutDto(
                br.com.fiap.rei_dos_piratas.domain.Enum.StatusNotaFiscalEnum.CANCELADA, 123, 1, "3526", null, null, true));

        mvc.perform(post("/web/pedidos/10/nota-fiscal/cancelar"))
                .andExpect(redirectedUrl("/web/pedidos/10"))
                .andExpect(flash().attribute("successMessage", containsString("CANCELADA")));
    }

    @Test
    void cancelarNotaFiscalRecusadaDeveMostrarAMensagem() throws Exception {
        when(pedidos.cancelarNotaFiscal(10L)).thenThrow(new br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException(
                "Prazo de cancelamento expirado"));

        mvc.perform(post("/web/pedidos/10/nota-fiscal/cancelar"))
                .andExpect(redirectedUrl("/web/pedidos/10"))
                .andExpect(flash().attribute("errorMessage", "Prazo de cancelamento expirado"));
    }
}
