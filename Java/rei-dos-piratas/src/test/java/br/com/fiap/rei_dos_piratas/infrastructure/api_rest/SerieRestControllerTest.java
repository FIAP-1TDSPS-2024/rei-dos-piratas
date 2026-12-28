package br.com.fiap.rei_dos_piratas.infrastructure.api_rest;

import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import br.com.fiap.rei_dos_piratas.interfaces.controller.SerieController;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.SerieOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.exception.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Import(GlobalExceptionHandler.class)
@AutoConfigureMockMvc(addFilters = false)
@WebMvcTest(SerieRestController.class)
class SerieRestControllerTest {

    @Autowired MockMvc mvc;
    @MockBean SerieController controller;

    @Test
    void cadastraEDevolveOId() throws Exception {
        when(controller.cadastrar("Bleach")).thenReturn(new SerieOutDto(5L, "Bleach"));

        mvc.perform(post("/produtos/series").contentType(MediaType.APPLICATION_JSON).content("{\"nome\":\"Bleach\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.id").value(5));
    }

    @Test
    void renomeiaPeloId() throws Exception {
        when(controller.renomear(5L, "Outro mundo")).thenReturn(new SerieOutDto(5L, "Outro mundo"));

        mvc.perform(put("/produtos/series/5").contentType(MediaType.APPLICATION_JSON).content("{\"nome\":\"Outro mundo\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.nome").value("Outro mundo"));
    }

    @Test
    void nomeRecusadoResponde400ComAMensagem() throws Exception {
        when(controller.cadastrar("Naruto")).thenThrow(new RegraDeNegocioException("Já existe uma série com esse nome."));

        mvc.perform(post("/produtos/series").contentType(MediaType.APPLICATION_JSON).content("{\"nome\":\"Naruto\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("Já existe uma série com esse nome."));
    }

    @Test
    void listaAsSeries() throws Exception {
        when(controller.listar()).thenReturn(java.util.List.of(new SerieOutDto(5L, "Bleach")));

        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/produtos/series"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(5)).andExpect(jsonPath("$[0].nome").value("Bleach"));
    }
}
