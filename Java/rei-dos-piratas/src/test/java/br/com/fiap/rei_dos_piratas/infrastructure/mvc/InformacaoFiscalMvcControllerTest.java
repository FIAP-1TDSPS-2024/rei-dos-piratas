package br.com.fiap.rei_dos_piratas.infrastructure.mvc;

import br.com.fiap.rei_dos_piratas.domain.entity.Page;
import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.UniqueKeyDuplicatedException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.ValidacaoException;
import br.com.fiap.rei_dos_piratas.interfaces.controller.InformacaoFiscalController;
import br.com.fiap.rei_dos_piratas.interfaces.dto.fiscal.CatalogoFiscalOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.fiscal.CodigoFiscalOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.fiscal.InformacaoFiscalInDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.fiscal.InformacaoFiscalOutDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(InformacaoFiscalMvcController.class)
@AutoConfigureMockMvc(addFilters = false)
@WithMockUser(roles = "PRODUTO_WRITE")
class InformacaoFiscalMvcControllerTest {

    @Autowired MockMvc mvc;
    @MockBean InformacaoFiscalController controller;

    private static CodigoFiscalOutDto c(long id, String codigo, String nome) {
        return new CodigoFiscalOutDto(id, codigo, nome, null);
    }

    private final InformacaoFiscalOutDto shopee = new InformacaoFiscalOutDto(1L, "Padrão Shopee", "Configuração atual",
            c(49030000, "49030000", "Álbuns infantis"), c(0, "0", "Nacional"), c(5102, "5102", "Venda no estado"),
            c(6102, "6102", "Venda para outro estado"), c(102, "102", "Sem permissão de crédito"), c(1, "UN", "Unidade"),
            c(49, "49", "Outras saídas"), c(49, "49", "Outras saídas"), null);

    @BeforeEach
    void catalogo() {
        when(controller.catalogo()).thenReturn(new CatalogoFiscalOutDto(
                List.of(c(49030000, "49030000", "Álbuns infantis"), c(49019900, "49019900", "Outros livros")),
                List.of(c(0, "0", "Nacional"), c(2, "2", "Estrangeira, mercado interno")),
                List.of(c(5102, "5102", "Venda no estado"), c(6102, "6102", "Venda para outro estado"),
                        c(6108, "6108", "Venda a não contribuinte")),
                List.of(c(102, "102", "Sem permissão de crédito"), c(300, "300", "Imune")),
                List.of(c(49, "49", "Outras saídas")), List.of(), List.of(c(1, "UN", "Unidade"))));
    }

    @Test
    void listaMostraOsPerfisComOsCodigos() throws Exception {
        when(controller.listAll(0, 20)).thenReturn(new Page<>(1, 0, List.of(shopee)));

        String pagina = mvc.perform(get("/web/informacoes-fiscais"))
                .andExpect(status().isOk()).andExpect(view().name("informacoes-fiscais"))
                .andReturn().getResponse().getContentAsString();

        assertThat(pagina).contains("Padrão Shopee", "49030000", "102", "5102", "6102",
                "/web/informacoes-fiscais/1/editar", "/web/informacoes-fiscais/novo");
    }

    @Test
    void listaVaziaConvidaACadastrar() throws Exception {
        when(controller.listAll(0, 20)).thenReturn(new Page<>(0, 0, List.of()));

        String pagina = mvc.perform(get("/web/informacoes-fiscais"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertThat(pagina).contains("Nenhum perfil fiscal cadastrado");
    }

    @Test
    void formularioNovoOfereceOsCodigosDoCatalogo() throws Exception {
        String pagina = mvc.perform(get("/web/informacoes-fiscais/novo"))
                .andExpect(status().isOk()).andExpect(view().name("informacao-fiscal-form"))
                .andReturn().getResponse().getContentAsString();

        assertThat(pagina).contains("name=\"ncmId\"", "name=\"cfopEstadualId\"", "name=\"cfopInterestadualId\"",
                "name=\"csosnId\"", "name=\"cstPisId\"", "name=\"cstCofinsId\"", "name=\"cestId\"",
                "name=\"unidadeId\"", "name=\"origemId\"",
                "49019900 - Outros livros", "6108 - Venda a não contribuinte", "300 - Imune", "UN - Unidade");
    }

    @Test
    void formularioDeEdicaoVemPreenchido() throws Exception {
        when(controller.findById(1L)).thenReturn(shopee);

        String pagina = mvc.perform(get("/web/informacoes-fiscais/1/editar"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertThat(pagina).contains("value=\"Padr&atilde;o Shopee\"");
        assertThat(pagina).containsPattern("<option value=\"49030000\" selected=\"selected\"");
        assertThat(pagina).containsPattern("<option value=\"6102\" selected=\"selected\"");
    }

    @Test
    void salvarNovoCriaEVoltaParaALista() throws Exception {
        when(controller.create(any())).thenReturn(shopee);

        mvc.perform(post("/web/informacoes-fiscais/salvar")
                        .param("nome", "Padrão Shopee").param("ncmId", "49030000").param("origemId", "0")
                        .param("cfopEstadualId", "5102").param("cfopInterestadualId", "6102").param("csosnId", "102")
                        .param("unidadeId", "1").param("cstPisId", "49").param("cstCofinsId", "49").param("cestId", ""))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/web/informacoes-fiscais"))
                .andExpect(flash().attribute("successMessage", "Perfil fiscal salvo."));

        verify(controller).create(new InformacaoFiscalInDto("Padrão Shopee", null, 49030000L, 0L, 5102L, 6102L, 102L,
                1L, 49L, 49L, null));
    }

    @Test
    void salvarExistenteAtualiza() throws Exception {
        when(controller.update(eq(1L), any())).thenReturn(shopee);

        mvc.perform(post("/web/informacoes-fiscais/salvar").param("id", "1").param("nome", "Padrão Shopee"))
                .andExpect(redirectedUrl("/web/informacoes-fiscais"));

        verify(controller).update(eq(1L), any());
        verify(controller, never()).create(any());
    }

    @Test
    void salvarComErroDeValidacaoVoltaAoFormularioComOsErros() throws Exception {
        when(controller.create(any())).thenThrow(new ValidacaoException(Map.of("cfopEstadual",
                "O CFOP de venda no mesmo estado deve começar com 5")));

        mvc.perform(post("/web/informacoes-fiscais/salvar").param("nome", "Perfil errado").param("cfopEstadualId", "6102"))
                .andExpect(redirectedUrl("/web/informacoes-fiscais/novo"))
                .andExpect(flash().attribute("errosValidacao", Map.of("cfopEstadual",
                        "O CFOP de venda no mesmo estado deve começar com 5")))
                .andExpect(flash().attributeExists("perfil"));
    }

    @Test
    void salvarComNomeRepetidoMostraAMensagem() throws Exception {
        when(controller.update(eq(2L), any())).thenThrow(new UniqueKeyDuplicatedException("Já existe um perfil fiscal chamado \"Padrão Shopee\"."));

        mvc.perform(post("/web/informacoes-fiscais/salvar").param("id", "2").param("nome", "Padrão Shopee"))
                .andExpect(redirectedUrl("/web/informacoes-fiscais/2/editar"))
                .andExpect(flash().attribute("erroGeral", "Já existe um perfil fiscal chamado \"Padrão Shopee\"."));
    }

    @Test
    void errosDeValidacaoAparecemNoFormulario() throws Exception {
        String pagina = mvc.perform(get("/web/informacoes-fiscais/novo")
                        .flashAttr("errosValidacao", Map.of("csosn", "O CSOSN é obrigatório")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertThat(pagina).contains("O CSOSN é obrigatório");
    }

    @Test
    void excluirPerfilLivreAvisaSucesso() throws Exception {
        mvc.perform(post("/web/informacoes-fiscais/2/excluir"))
                .andExpect(redirectedUrl("/web/informacoes-fiscais"))
                .andExpect(flash().attribute("successMessage", "Perfil fiscal excluído."));

        verify(controller).delete(2L);
    }

    @Test
    void excluirPerfilEmUsoMostraAMensagem() throws Exception {
        doThrow(new RegraDeNegocioException("O perfil fiscal está em uso por 3 produto(s).")).when(controller).delete(1L);

        mvc.perform(post("/web/informacoes-fiscais/1/excluir"))
                .andExpect(redirectedUrl("/web/informacoes-fiscais"))
                .andExpect(flash().attribute("errorMessage", "O perfil fiscal está em uso por 3 produto(s)."));
    }
}
