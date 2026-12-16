package br.com.fiap.rei_dos_piratas.infrastructure.mvc;

import br.com.fiap.rei_dos_piratas.domain.entity.Page;
import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.ResourceNotFoundException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.UniqueKeyDuplicatedException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.ValidacaoException;
import br.com.fiap.rei_dos_piratas.interfaces.controller.CupomController;
import br.com.fiap.rei_dos_piratas.interfaces.dto.cupom.CatalogoRegrasCupomOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.cupom.CondicaoDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.cupom.CupomOutDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(CupomMvcController.class)
@AutoConfigureMockMvc(addFilters = false)
@WithMockUser(roles = "CUPOM_WRITE")
class CupomMvcControllerTest {

    @Autowired MockMvc mvc;
    @MockBean CupomController controller;

    private static CupomOutDto cupom(long id, String codigo, int usos, boolean ativo) {
        return new CupomOutDto(id, codigo, "Promoção de Natal", "ITENS", "PERCENTUAL", new BigDecimal("15"),
                new BigDecimal("40.00"), Instant.parse("2026-12-20T03:00:00Z"), Instant.parse("2027-01-20T03:00:00Z"),
                100, usos, 1, ativo, usos > 0, Instant.parse("2026-12-16T15:00:00Z"),
                List.of(new CupomOutDto.GrupoCondicoesOutDto(1,
                        List.of(new CondicaoDto("PRODUTO_CONDICAO", "IGUAL", "USADO")))));
    }

    @BeforeEach
    void catalogo() {
        when(controller.catalogo()).thenReturn(new CatalogoRegrasCupomOutDto(
                List.of(new CatalogoRegrasCupomOutDto.CampoOutDto("PRODUTO_CONDICAO", "Condição do produto", "PRODUTO",
                                "ENUM", List.of("NOVO", "USADO")),
                        new CatalogoRegrasCupomOutDto.CampoOutDto("PEDIDO_SUBTOTAL", "Subtotal do pedido", "PEDIDO",
                                "NUMERO", List.of())),
                List.of(new CatalogoRegrasCupomOutDto.OperadorOutDto("IGUAL", "é igual a",
                                List.of("TEXTO", "NUMERO", "DATA", "BOOLEANO", "ENUM"), "UM"),
                        new CatalogoRegrasCupomOutDto.OperadorOutDto("ENTRE", "está entre", List.of("NUMERO", "DATA"),
                                "DOIS"))));
    }

    @Test
    void listaMostraOsCuponsComUsosESituacao() throws Exception {
        when(controller.listar(0, 20)).thenReturn(new Page<>(1, 0,
                List.of(cupom(1, "NATAL15", 3, true), cupom(2, "VELHO", 0, false))));

        String pagina = mvc.perform(get("/web/cupons"))
                .andExpect(status().isOk()).andExpect(view().name("cupons"))
                .andReturn().getResponse().getContentAsString();

        assertThat(pagina).contains("NATAL15", "VELHO", "3 / 100", "Ativo", "Inativo", "15%",
                "/web/cupons/1/editar", "/web/cupons/1/desativar", "/web/cupons/2/reativar", "/web/cupons/novo");
    }

    @Test
    void navbarTemOLinkDosCuponsParaQuemTemCupomWrite() throws Exception {
        when(controller.listar(0, 20)).thenReturn(new Page<>(0, 0, List.of()));

        String pagina = mvc.perform(get("/web/cupons")).andReturn().getResponse().getContentAsString();

        assertThat(pagina).containsPattern("href=\"/web/cupons\"[^>]*>[\\s\\S]*?<span>Cupons</span>");
    }

    @Test
    void listaVaziaConvidaACadastrar() throws Exception {
        when(controller.listar(0, 20)).thenReturn(new Page<>(0, 0, List.of()));

        String pagina = mvc.perform(get("/web/cupons"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertThat(pagina).contains("Nenhum cupom cadastrado");
    }

    @Test
    void formularioNovoTrazOCatalogoParaAsCondicoes() throws Exception {
        String pagina = mvc.perform(get("/web/cupons/novo"))
                .andExpect(status().isOk()).andExpect(view().name("cupom-form"))
                .andReturn().getResponse().getContentAsString();

        assertThat(pagina).contains("Novo cupom", "Condição do produto", "data-tipo=\"ENUM\"",
                "data-opcoes=\"NOVO;USADO\"", "data-tipos=\"NUMERO DATA\"", "data-aridade=\"DOIS\"",
                "/assets/cupom-regras.js", "/web/cupons/salvar");
        // as opções só aparecem no modelo de condição (sem grupos ainda), não soltas na página
        assertThat(pagina.split("data-aridade=\"DOIS\"", -1)).hasSize(2);
        assertThat(pagina).contains("<datalist id=\"opcoes-PRODUTO_CONDICAO\">");
    }

    @Test
    void edicaoMostraAsCondicoesGravadas() throws Exception {
        when(controller.buscar(1L)).thenReturn(cupom(1, "NATAL15", 0, true));

        String pagina = mvc.perform(get("/web/cupons/1/editar"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertThat(pagina).contains("Editar cupom", "NATAL15", "2026-12-20T00:00", "2027-01-20T00:00",
                "name=\"grupos[0].condicoes[0].valor\"", "value=\"USADO\"");
        assertThat(pagina).doesNotContain("já foi usado");
    }

    @Test
    void edicaoDeCupomUsadoAvisaQueODescontoEAsCondicoesEstaoTravados() throws Exception {
        when(controller.buscar(1L)).thenReturn(cupom(1, "NATAL15", 2, true));

        String pagina = mvc.perform(get("/web/cupons/1/editar"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertThat(pagina).contains("já foi usado", "Condição do produto", "é igual a", "USADO");
        assertThat(pagina).doesNotContain("name=\"grupos[0].condicoes[0].valor\"", "name=\"codigo\"");
    }

    @Test
    void edicaoDeInexistenteVoltaParaALista() throws Exception {
        when(controller.buscar(9L)).thenThrow(new ResourceNotFoundException("Cupom 9 não encontrado."));

        mvc.perform(get("/web/cupons/9/editar"))
                .andExpect(redirectedUrl("/web/cupons"))
                .andExpect(flash().attribute("errorMessage", "Cupom 9 não encontrado."));
    }

    @Test
    void salvarNovoCriaComOsGruposEVoltaParaALista() throws Exception {
        mvc.perform(post("/web/cupons/salvar")
                        .param("codigo", "natal").param("alvo", "ITENS").param("tipoDesconto", "PERCENTUAL")
                        .param("valor", "15").param("validoDe", "2026-12-20T00:00").param("validoAte", "2027-01-20T00:00")
                        .param("grupos[0].condicoes[0].campo", "PEDIDO_SUBTOTAL")
                        .param("grupos[0].condicoes[0].operador", "ENTRE")
                        .param("grupos[0].condicoes[0].valor", "100;300")
                        .param("grupos[1].condicoes[0].campo", "PRODUTO_CONDICAO")
                        .param("grupos[1].condicoes[0].operador", "IGUAL")
                        .param("grupos[1].condicoes[0].valor", "USADO"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/web/cupons"))
                .andExpect(flash().attribute("successMessage", "Cupom salvo."));

        verify(controller).criar(argThat(dto -> dto.codigo().equals("natal")
                && dto.validoDe().equals(Instant.parse("2026-12-20T03:00:00Z"))
                && dto.grupos().size() == 2
                && dto.grupos().get(0).condicoes().get(0).equals(new CondicaoDto("PEDIDO_SUBTOTAL", "ENTRE", "100;300"))));
    }

    @Test
    void salvarEdicaoDeCupomUsadoMantemOsCamposTravados() throws Exception {
        when(controller.buscar(1L)).thenReturn(cupom(1, "NATAL15", 2, true));

        mvc.perform(post("/web/cupons/salvar").param("id", "1").param("descricao", "Nova")
                        .param("validoAte", "2027-02-01T00:00").param("limiteUsos", "200"))
                .andExpect(redirectedUrl("/web/cupons"));

        verify(controller).atualizar(eq(1L), argThat(dto -> dto.codigo().equals("NATAL15")
                && dto.valor().compareTo(new BigDecimal("15")) == 0
                && dto.grupos().size() == 1
                && dto.descricao().equals("Nova")
                && dto.limiteUsos() == 200));
        verify(controller, never()).criar(any());
    }

    @Test
    void salvarComErroDeValidacaoVoltaAoFormularioComOsErrosEOsDados() throws Exception {
        when(controller.criar(any())).thenThrow(new ValidacaoException(
                Map.of("periodoValido", "O fim da validade deve ser depois do início")));

        mvc.perform(post("/web/cupons/salvar").param("codigo", "natal")
                        .param("grupos[0].condicoes[0].campo", "PEDIDO_SUBTOTAL"))
                .andExpect(redirectedUrl("/web/cupons/novo"))
                .andExpect(flash().attribute("errosValidacao",
                        Map.of("periodoValido", "O fim da validade deve ser depois do início")))
                .andExpect(flash().attributeExists("cupom"));
    }

    @Test
    void salvarComCondicaoInvalidaMostraAMensagemDoDominio() throws Exception {
        when(controller.atualizar(eq(3L), any())).thenThrow(new RegraDeNegocioException("O operador ENTRE exige dois valores: mínimo;máximo."));
        when(controller.buscar(3L)).thenReturn(cupom(3, "X10", 0, true));

        mvc.perform(post("/web/cupons/salvar").param("id", "3").param("codigo", "X10"))
                .andExpect(redirectedUrl("/web/cupons/3/editar"))
                .andExpect(flash().attribute("erroGeral", "O operador ENTRE exige dois valores: mínimo;máximo."));
    }

    @Test
    void codigoRepetidoVoltaAoFormulario() throws Exception {
        when(controller.criar(any())).thenThrow(new UniqueKeyDuplicatedException("Já existe um cupom com esse código."));

        mvc.perform(post("/web/cupons/salvar").param("codigo", "natal"))
                .andExpect(redirectedUrl("/web/cupons/novo"))
                .andExpect(flash().attribute("erroGeral", "Já existe um cupom com esse código."));
    }

    @Test
    void formularioComErroMostraOsErrosEOsDadosDigitados() throws Exception {
        br.com.fiap.rei_dos_piratas.interfaces.dto.cupom.CupomWebForm form =
                new br.com.fiap.rei_dos_piratas.interfaces.dto.cupom.CupomWebForm();
        form.setCodigo("DIGITADO");

        String pagina = mvc.perform(get("/web/cupons/novo").flashAttr("cupom", form)
                        .flashAttr("errosValidacao", Map.of("periodoValido", "O fim da validade deve ser depois do início")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertThat(pagina).contains("DIGITADO", "O fim da validade deve ser depois do início");
    }

    @Test
    void desativarEReativar() throws Exception {
        mvc.perform(post("/web/cupons/1/desativar"))
                .andExpect(redirectedUrl("/web/cupons"))
                .andExpect(flash().attribute("successMessage", "Cupom desativado."));
        mvc.perform(post("/web/cupons/1/reativar"))
                .andExpect(redirectedUrl("/web/cupons"))
                .andExpect(flash().attribute("successMessage", "Cupom reativado."));

        verify(controller).desativar(1L);
        verify(controller).reativar(1L);
    }

    @Test
    void erroAoDesativarViraMensagem() throws Exception {
        when(controller.desativar(9L)).thenThrow(new ResourceNotFoundException("Cupom 9 não encontrado."));

        mvc.perform(post("/web/cupons/9/desativar"))
                .andExpect(redirectedUrl("/web/cupons"))
                .andExpect(flash().attribute("errorMessage", "Cupom 9 não encontrado."));
    }
}
