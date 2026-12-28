package br.com.fiap.rei_dos_piratas.infrastructure.api_rest;

import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import br.com.fiap.rei_dos_piratas.interfaces.controller.GeneroController;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.GeneroOutDto;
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
@WebMvcTest(GeneroRestController.class)
class GeneroRestControllerTest {

    @Autowired MockMvc mvc;
    @MockBean GeneroController controller;

    @Test
    void cadastraEDevolveOCodigoGerado() throws Exception {
        when(controller.cadastrar("Isekai")).thenReturn(new GeneroOutDto("ISEKAI", "Isekai"));

        mvc.perform(post("/produtos/generos").contentType(MediaType.APPLICATION_JSON).content("{\"nome\":\"Isekai\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.codigo").value("ISEKAI"));
    }

    @Test
    void renomeiaPeloCodigo() throws Exception {
        when(controller.renomear("ISEKAI", "Outro mundo")).thenReturn(new GeneroOutDto("ISEKAI", "Outro mundo"));

        mvc.perform(put("/produtos/generos/ISEKAI").contentType(MediaType.APPLICATION_JSON).content("{\"nome\":\"Outro mundo\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.nome").value("Outro mundo"));
    }

    @Test
    void nomeRecusadoResponde400ComAMensagem() throws Exception {
        when(controller.cadastrar("Ação")).thenThrow(new RegraDeNegocioException("Já existe um gênero com esse nome."));

        mvc.perform(post("/produtos/generos").contentType(MediaType.APPLICATION_JSON).content("{\"nome\":\"Ação\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("Já existe um gênero com esse nome."));
    }
}
