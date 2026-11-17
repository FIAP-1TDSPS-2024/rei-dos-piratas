package br.com.fiap.rei_dos_piratas.infrastructure.api_rest;

import br.com.fiap.rei_dos_piratas.domain.entity.Page;
import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.ValidacaoException;
import br.com.fiap.rei_dos_piratas.interfaces.controller.InformacaoFiscalController;
import br.com.fiap.rei_dos_piratas.interfaces.dto.fiscal.CatalogoFiscalOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.fiscal.CodigoFiscalOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.fiscal.InformacaoFiscalInDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.fiscal.InformacaoFiscalOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.exception.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.is;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@Import(GlobalExceptionHandler.class)
@AutoConfigureMockMvc(addFilters = false)
@WebMvcTest(InformacaoFiscalRestController.class)
class InformacaoFiscalRestControllerTest {

    @Autowired MockMvc mvc;
    @MockBean InformacaoFiscalController controller;

    private static CodigoFiscalOutDto c(long id, String codigo, String nome) {
        return new CodigoFiscalOutDto(id, codigo, nome, null);
    }

    private InformacaoFiscalOutDto perfil() {
        return new InformacaoFiscalOutDto(1L, "Padrão Shopee", "Atual", c(49030000, "49030000", "Álbuns infantis"),
                c(0, "0", "Nacional"), c(5102, "5102", "Venda"), c(6102, "6102", "Venda"), c(102, "102", "Sem crédito"),
                c(1, "UN", "Unidade"), c(49, "49", "Outras saídas"), c(49, "49", "Outras saídas"), null);
    }

    private static final String CORPO = """
            {"nome":"Padrão Shopee", "descricao":"Atual", "ncm_id":49030000, "origem_id":0, "cfop_estadual_id":5102,
             "cfop_interestadual_id":6102, "csosn_id":102, "unidade_id":1, "cst_pis_id":49, "cst_cofins_id":49}
            """;

    @Test
    void listaPaginada() throws Exception {
        when(controller.listAll(0, 10)).thenReturn(new Page<>(1, 0, List.of(perfil())));

        mvc.perform(get("/informacoes-fiscais"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page_items[0].nome", is("Padrão Shopee")))
                .andExpect(jsonPath("$.page_items[0].ncm.codigo", is("49030000")))
                .andExpect(jsonPath("$.page_items[0].unidade.codigo", is("UN")));
    }

    @Test
    void listaVaziaResponde204() throws Exception {
        when(controller.listAll(0, 10)).thenReturn(new Page<>(0, 0, List.of()));

        mvc.perform(get("/informacoes-fiscais")).andExpect(status().isNoContent());
    }

    @Test
    void catalogoTrazOsCodigos() throws Exception {
        when(controller.catalogo()).thenReturn(new CatalogoFiscalOutDto(List.of(c(49030000, "49030000", "Álbuns")),
                List.of(), List.of(c(5102, "5102", "Venda")), List.of(), List.of(), List.of(), List.of(c(1, "UN", "Unidade"))));

        mvc.perform(get("/informacoes-fiscais/catalogo"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ncms[0].codigo", is("49030000")))
                .andExpect(jsonPath("$.cfops[0].id", is(5102)))
                .andExpect(jsonPath("$.unidades[0].codigo", is("UN")));
    }

    @Test
    void buscaPorId() throws Exception {
        when(controller.findById(1L)).thenReturn(perfil());

        mvc.perform(get("/informacoes-fiscais/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cfop_interestadual.codigo", is("6102")));
    }

    @Test
    void criaResponde201() throws Exception {
        when(controller.create(any())).thenReturn(perfil());

        mvc.perform(post("/informacoes-fiscais").contentType(MediaType.APPLICATION_JSON).content(CORPO))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", is(1)));
        verify(controller).create(new InformacaoFiscalInDto("Padrão Shopee", "Atual", 49030000L, 0L, 5102L, 6102L,
                102L, 1L, 49L, 49L, null));
    }

    @Test
    void criarComRegraVioladaResponde400ComOsCampos() throws Exception {
        when(controller.create(any())).thenThrow(new ValidacaoException(Map.of("cfopEstadual", "CFOP 5999 não cadastrado")));

        mvc.perform(post("/informacoes-fiscais").contentType(MediaType.APPLICATION_JSON).content(CORPO))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.cfopEstadual", is("CFOP 5999 não cadastrado")));
    }

    @Test
    void atualizaPeloIdDoCaminho() throws Exception {
        when(controller.update(eq(1L), any())).thenReturn(perfil());

        mvc.perform(put("/informacoes-fiscais/1").contentType(MediaType.APPLICATION_JSON).content(CORPO))
                .andExpect(status().isOk());
        verify(controller).update(eq(1L), any());
    }

    @Test
    void excluiResponde204() throws Exception {
        mvc.perform(delete("/informacoes-fiscais/2")).andExpect(status().isNoContent());

        verify(controller).delete(2L);
    }

    @Test
    void excluirPerfilEmUsoResponde400() throws Exception {
        doThrow(new RegraDeNegocioException("O perfil fiscal está em uso por 3 produto(s)."))
                .when(controller).delete(1L);

        mvc.perform(delete("/informacoes-fiscais/1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", is("O perfil fiscal está em uso por 3 produto(s).")));
    }
}
