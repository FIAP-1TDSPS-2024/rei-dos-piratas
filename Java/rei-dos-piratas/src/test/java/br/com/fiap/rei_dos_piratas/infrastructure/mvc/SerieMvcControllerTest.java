package br.com.fiap.rei_dos_piratas.infrastructure.mvc;

import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import br.com.fiap.rei_dos_piratas.interfaces.controller.SerieController;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.SerieOutDto;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(SerieMvcController.class)
@AutoConfigureMockMvc(addFilters = false)
@WithMockUser(roles = "PRODUTO_WRITE")
class SerieMvcControllerTest {

    private static final String TELA = "/web/produtos/series/editar";

    @Autowired MockMvc mvc;
    @MockBean SerieController controller;

    @Test
    void telaListaAsSeriesEOFormularioDeCadastro() throws Exception {
        when(controller.listar()).thenReturn(List.of(new SerieOutDto(5L, "Naruto")));

        String pagina = mvc.perform(get(TELA)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertThat(pagina).contains("Nova série", "value=\"5\"", "value=\"Naruto\"", "action=\"" + TELA + "\"");
    }

    @Test
    void semIdCadastra() throws Exception {
        when(controller.cadastrar("Bleach")).thenReturn(new SerieOutDto(6L, "Bleach"));

        mvc.perform(post(TELA).param("nome", "Bleach")).andExpect(redirectedUrl(TELA))
                .andExpect(flash().attribute("successMessage", "Série salva."));
        verify(controller).cadastrar("Bleach");
    }

    @Test
    void comIdRenomeia() throws Exception {
        mvc.perform(post(TELA).param("id", "5").param("nome", "Naruto!")).andExpect(redirectedUrl(TELA));

        verify(controller).renomear(5L, "Naruto!");
    }

    @Test
    void nomeRecusadoMostraAMensagem() throws Exception {
        when(controller.cadastrar("Naruto")).thenThrow(new RegraDeNegocioException("Já existe uma série com esse nome."));

        mvc.perform(post(TELA).param("nome", "Naruto")).andExpect(redirectedUrl(TELA))
                .andExpect(flash().attribute("errorMessage", "Já existe uma série com esse nome."));
    }
}
