package br.com.fiap.rei_dos_piratas.infrastructure.mvc;

import br.com.fiap.rei_dos_piratas.domain.Enum.CondicaoEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.DirecaoOrdenacaoEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.OrdenacaoEstoqueEnum;
import br.com.fiap.rei_dos_piratas.domain.entity.FiltroEstoque;
import br.com.fiap.rei_dos_piratas.domain.entity.FiltroProduto;
import br.com.fiap.rei_dos_piratas.domain.entity.Page;
import br.com.fiap.rei_dos_piratas.domain.exceptions.EstoqueDesatualizadoException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.ValidacaoException;
import br.com.fiap.rei_dos_piratas.interfaces.controller.EstoqueController;
import br.com.fiap.rei_dos_piratas.interfaces.controller.SerieController;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.AjusteEstoqueOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.EstoqueInDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.ItemEstoqueOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.SerieOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.exception.GlobalExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(EstoqueMvcController.class)
@Import(GlobalExceptionHandler.class)
@AutoConfigureMockMvc(addFilters = false)
@WithMockUser(roles = "PRODUTO_WRITE")
class EstoqueMvcControllerTest {
    private static final String TELA = "/web/produtos/estoque/editar";
    private static final OffsetDateTime AGORA = OffsetDateTime.parse("2026-12-29T14:32:00-03:00");

    @Autowired MockMvc mvc;
    @MockBean EstoqueController controller;
    @MockBean SerieController series;

    @BeforeEach
    void doisProdutos() {
        when(series.listar()).thenReturn(List.of(new SerieOutDto(5L, "Naruto")));
        when(controller.pesquisar(any(), anyInt(), anyInt())).thenReturn(new Page<>(3, 1, List.of(
                new ItemEstoqueOutDto(1L, "Naruto <3>", "Naruto", 3, CondicaoEnum.USADO, new BigDecimal("1019.90"), true,
                        "https://imagem", 13, new AjusteEstoqueOutDto(1L, 10, 13, "Ana Souza", AGORA)),
                new ItemEstoqueOutDto(2L, "Boneco", null, null, CondicaoEnum.NOVO, new BigDecimal("5.00"), false, null, 0, null)), 102L));
    }

    private String pagina(MockHttpServletRequestBuilder pedido) throws Exception {
        return mvc.perform(pedido.locale(java.util.Locale.of("pt", "BR"))).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    @Test
    void tabelaMostraOsProdutosComLinkEUltimoAjuste() throws Exception {
        String pagina = pagina(get(TELA));

        assertThat(pagina).contains("href=\"/web/produtos/1\"", "Naruto &lt;3&gt;", "vol. 3", "Usado", "R$ 1.019,90",
                "src=\"https://imagem\"", "Ativo", "Desativado", "102 produtos", "/assets/estoque.js");
        assertThat(pagina).contains("Atualizado: 10 → 13, em 29/12/2026 às 14h32, por Ana Souza");
        assertThat(pagina).doesNotContain("Naruto <3>");
    }

    @Test
    void tabelaTemCabecalhosLegendaERotulosComONomeDoProduto() throws Exception {
        String pagina = pagina(get(TELA));

        assertThat(pagina).contains("<caption", "scope=\"col\"", "scope=\"row\"",
                "aria-label=\"Tirar 1 unidade de Boneco\"", "aria-label=\"Somar 1 unidade a Boneco\"",
                "aria-label=\"Estoque de Boneco\"");
        assertThat(pagina.split("role=\"status\"", -1)).as("um único aviso falado").hasSize(2);
    }

    @Test
    void formularioDaLinhaFuncionaSemJavaScript() throws Exception {
        String pagina = pagina(get(TELA).param("busca", "naruto").param("pageNumber", "1"));

        assertThat(pagina).containsPattern("<form[^>]*method=\"post\"[^>]*action=\"" + TELA + "\\?busca=naruto&amp;pageSize=50&amp;pageNumber=1\"");
        assertThat(pagina).containsPattern("name=\"estoqueEsperado\"[^>]*value=\"13\"")
                .containsPattern("name=\"ajuste\"[^>]*value=\"-1\"").containsPattern("name=\"ajuste\"[^>]*value=\"1\"");
    }

    @Test
    void padraoSaoCinquentaAtivosEOsFiltrosChegamAPesquisa() throws Exception {
        pagina(get(TELA));
        verify(controller).pesquisar(new FiltroEstoque(FiltroProduto.vazio(), false, false, null, DirecaoOrdenacaoEnum.ASC), 0, 50);

        pagina(get(TELA).param("busca", "one piece").param("serie", "5").param("condicao", "NOVO").param("semEstoque", "true")
                .param("desativados", "true").param("ordenarPor", "ESTOQUE").param("direcao", "DESC").param("pageNumber", "2").param("pageSize", "20"));
        verify(controller).pesquisar(new FiltroEstoque(
                new FiltroProduto("one piece", null, null, null, null, CondicaoEnum.NOVO, false, false, null, null, 5L),
                true, true, OrdenacaoEstoqueEnum.ESTOQUE, DirecaoOrdenacaoEnum.DESC), 2, 20);
    }

    @Test
    void paginacaoMantemOsFiltrosEOFormularioMostraOsMarcados() throws Exception {
        String pagina = pagina(get(TELA).param("busca", "a&b").param("semEstoque", "true").param("ordenarPor", "NOME"));

        assertThat(pagina).contains("busca=a%26b", "semEstoque=true", "ordenarPor=NOME", "pageNumber=0\"", "pageNumber=2\"");
        assertThat(pagina).containsPattern("name=\"semEstoque\"[^>]*checked").contains("value=\"a&amp;b\"");
    }

    @Test
    void filtroInvalidoMostraOErroSemQuebrarATela() throws Exception {
        when(controller.pesquisar(any(), anyInt(), anyInt())).thenThrow(new ValidacaoException(Map.of("produto.busca", "A busca deve ter entre 2 e 100 caracteres")));

        assertThat(pagina(get(TELA).param("busca", "x"))).contains("A busca deve ter entre 2 e 100 caracteres", "role=\"alert\"");
        assertThat(pagina(get(TELA).param("ordenarPor", "INEXISTENTE"))).contains("role=\"alert\"");
    }

    // ---- Sem JavaScript: grava e volta para a mesma página ----

    @Test
    void botaoMandaADiferencaEVoltaParaAMesmaPagina() throws Exception {
        when(controller.atualizar(new EstoqueInDto(1L, 1, null, null))).thenReturn(new AjusteEstoqueOutDto(1L, 13, 14, null, AGORA));

        mvc.perform(post(TELA + "?busca=naruto&pageSize=50&pageNumber=1").param("produtoId", "1").param("ajuste", "1")
                        .param("estoque", "13").param("estoqueEsperado", "13"))
                .andExpect(redirectedUrl(TELA + "?busca=naruto&pageSize=50&pageNumber=1#produto-1"))
                .andExpect(flash().attribute("successMessage", containsString("13 → 14")));
    }

    @Test
    void valorDigitadoVaiComOQueEstavaNaTela() throws Exception {
        when(controller.atualizar(new EstoqueInDto(1L, null, 25, 13))).thenThrow(new EstoqueDesatualizadoException(8));

        mvc.perform(post(TELA).param("produtoId", "1").param("estoque", "25").param("estoqueEsperado", "13"))
                .andExpect(redirectedUrl(TELA + "?pageSize=50&pageNumber=0#produto-1"))
                .andExpect(flash().attribute("errorMessage", containsString("8 unidades")));
    }

    @Test
    void botaoDepoisDeDigitarSomaAoValorDigitado() throws Exception {
        when(controller.atualizar(any())).thenReturn(new AjusteEstoqueOutDto(1L, 13, 21, null, AGORA));

        mvc.perform(post(TELA).param("produtoId", "1").param("ajuste", "1").param("estoque", "20").param("estoqueEsperado", "13"))
                .andExpect(status().is3xxRedirection());

        verify(controller).atualizar(new EstoqueInDto(1L, null, 21, 13));
    }

    @Test
    void valorQueNaoENumeroVoltaComMensagem() throws Exception {
        mvc.perform(post(TELA).param("produtoId", "1").param("estoque", "abc").param("estoqueEsperado", "13"))
                .andExpect(status().is3xxRedirection()).andExpect(flash().attributeExists("errorMessage"));
    }

    // ---- Com JavaScript: JSON ----

    @Test
    void scriptGravaPorJsonERecebeConflitoComOValorAtual() throws Exception {
        when(controller.atualizar(new EstoqueInDto(1L, 2, null, null))).thenReturn(new AjusteEstoqueOutDto(1L, 13, 15, null, AGORA));
        when(controller.atualizar(new EstoqueInDto(1L, null, 25, 13))).thenThrow(new EstoqueDesatualizadoException(8));

        mvc.perform(post(TELA).contentType(MediaType.APPLICATION_JSON).content("{\"produto_id\":1,\"ajuste\":2}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.estoque").value(15))
                .andExpect(jsonPath("$.atualizado_em").value("2026-12-29T14:32:00-03:00"));
        mvc.perform(post(TELA).contentType(MediaType.APPLICATION_JSON).content("{\"produto_id\":1,\"estoque\":25,\"estoque_esperado\":13}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.estoque_atual").value(8));
    }

    @Test
    void scriptReleOEstoqueDeUmProduto() throws Exception {
        when(controller.consultar(1L)).thenReturn(6);

        mvc.perform(get(TELA).param("produto", "1")).andExpect(status().isOk()).andExpect(jsonPath("$.estoque").value(6));
    }
}
