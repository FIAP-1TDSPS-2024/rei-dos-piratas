package br.com.fiap.rei_dos_piratas.infrastructure.api_rest;

import br.com.fiap.rei_dos_piratas.domain.exceptions.EstoqueDesatualizadoException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import br.com.fiap.rei_dos_piratas.interfaces.controller.EstoqueController;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.AjusteEstoqueOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.EstoqueInDto;
import br.com.fiap.rei_dos_piratas.interfaces.exception.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.OffsetDateTime;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Import(GlobalExceptionHandler.class)
@AutoConfigureMockMvc(addFilters = false)
@WebMvcTest(EstoqueRestController.class)
class EstoqueRestControllerTest {
    @Autowired MockMvc mvc;
    @MockBean EstoqueController controller;

    private ResultActions enviar(String corpo) throws Exception {
        return mvc.perform(put("/produtos/estoque").contentType(MediaType.APPLICATION_JSON).content(corpo));
    }

    @Test
    void ajusteDevolveAnteriorEAtual() throws Exception {
        when(controller.atualizar(new EstoqueInDto(1L, 3, null, null))).thenReturn(
                new AjusteEstoqueOutDto(1L, 10, 13, null, OffsetDateTime.parse("2026-12-29T14:32:00-03:00")));

        enviar("{\"produto_id\":1,\"ajuste\":3}").andExpect(status().isOk())
                .andExpect(jsonPath("$.estoque_anterior").value(10)).andExpect(jsonPath("$.estoque").value(13))
                .andExpect(jsonPath("$.atualizado_em").value("2026-12-29T14:32:00-03:00"));
    }

    @Test
    void estoqueJaMudadoResponde409ComOValorAtual() throws Exception {
        when(controller.atualizar(new EstoqueInDto(1L, null, 25, 10))).thenThrow(new EstoqueDesatualizadoException(8));

        enviar("{\"produto_id\":1,\"estoque\":25,\"estoque_esperado\":10}").andExpect(status().isConflict())
                .andExpect(jsonPath("$.estoque_atual").value(8)).andExpect(jsonPath("$.message").isNotEmpty());
    }

    @Test
    void pedidoAmbiguoResponde400() throws Exception {
        when(controller.atualizar(new EstoqueInDto(1L, 1, 5, 4))).thenThrow(new RegraDeNegocioException("Um ou outro."));

        enviar("{\"produto_id\":1,\"ajuste\":1,\"estoque\":5,\"estoque_esperado\":4}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Um ou outro."));
    }
}
