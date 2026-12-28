package br.com.fiap.rei_dos_piratas.infrastructure.mvc;

import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import br.com.fiap.rei_dos_piratas.interfaces.controller.GeneroController;
import br.com.fiap.rei_dos_piratas.interfaces.controller.ProdutoController;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.GeneroOutDto;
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

@WebMvcTest(GeneroMvcController.class)
@AutoConfigureMockMvc(addFilters = false)
@WithMockUser(roles = "PRODUTO_WRITE")
class GeneroMvcControllerTest {

    private static final String TELA = "/web/produtos/generos/editar";

    @Autowired MockMvc mvc;
    @MockBean GeneroController controller;
    @MockBean ProdutoController produtos;

    @Test
    void telaListaOsGenerosEOFormularioDeCadastro() throws Exception {
        when(produtos.listarGeneros()).thenReturn(List.of(new GeneroOutDto("ACAO", "Ação")));

        String pagina = mvc.perform(get(TELA)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertThat(pagina).contains("Novo gênero", "value=\"ACAO\"", "value=\"Ação\"", "action=\"" + TELA + "\"");
    }

    @Test
    void semCodigoCadastra() throws Exception {
        when(controller.cadastrar("Isekai")).thenReturn(new GeneroOutDto("ISEKAI", "Isekai"));

        mvc.perform(post(TELA).param("nome", "Isekai")).andExpect(redirectedUrl(TELA))
                .andExpect(flash().attribute("successMessage", "Gênero salvo."));
        verify(controller).cadastrar("Isekai");
    }

    @Test
    void comCodigoRenomeia() throws Exception {
        mvc.perform(post(TELA).param("codigo", "ACAO").param("nome", "Ação!")).andExpect(redirectedUrl(TELA));

        verify(controller).renomear("ACAO", "Ação!");
    }

    @Test
    void nomeRecusadoMostraAMensagem() throws Exception {
        when(controller.cadastrar("Ação")).thenThrow(new RegraDeNegocioException("Já existe um gênero com esse nome."));

        mvc.perform(post(TELA).param("nome", "Ação")).andExpect(redirectedUrl(TELA))
                .andExpect(flash().attribute("errorMessage", "Já existe um gênero com esse nome."));
    }
}
