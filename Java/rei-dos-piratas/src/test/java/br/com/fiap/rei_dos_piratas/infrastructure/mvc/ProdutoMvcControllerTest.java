package br.com.fiap.rei_dos_piratas.infrastructure.mvc;

import org.springframework.security.test.context.support.WithAnonymousUser;
import br.com.fiap.rei_dos_piratas.domain.Enum.CategoriaEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.CondicaoEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.DirecaoOrdenacaoEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.OrdenacaoProdutoEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.TipoConta;
import br.com.fiap.rei_dos_piratas.domain.entity.FiltroProduto;
import br.com.fiap.rei_dos_piratas.domain.entity.Page;
import br.com.fiap.rei_dos_piratas.domain.entity.ResultadoPesquisa;
import br.com.fiap.rei_dos_piratas.domain.exceptions.ArmazenamentoArquivoException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import br.com.fiap.rei_dos_piratas.infrastructure.security.CustomUserDetails;
import br.com.fiap.rei_dos_piratas.interfaces.controller.ProdutoController;
import br.com.fiap.rei_dos_piratas.interfaces.controller.SerieController;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.GeneroOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.ProdutoOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.SerieOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.UploadImagemProdutoOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.exception.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.context.TestSecurityContextHolder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Telas de produto: imagem enviada direto ao S3 por URL pré-assinada; o produto guarda só a chave. */
@WebMvcTest(ProdutoMvcController.class)
@Import(GlobalExceptionHandler.class)
@AutoConfigureMockMvc(addFilters = false)
@WithMockUser(roles = "PRODUTO_WRITE")
class ProdutoMvcControllerTest {

    private static final String CHAVE = "produtos/3f2b9c1e-8d4a-4b6f-9e2a-1c5d7e9f0a1b/imagem.png";
    private static final String URL_ASSINADA = "https://bucket.s3.amazonaws.com/" + CHAVE + "?X-Amz-Signature=abc";

    @Autowired MockMvc mvc;
    @MockBean ProdutoController controller;
    @MockBean SerieController series;
    @MockBean br.com.fiap.rei_dos_piratas.interfaces.controller.InformacaoFiscalController informacoesFiscais;

    private ProdutoOutDto produtoComImagem() {
        return new ProdutoOutDto(7L, "One Piece Volume 100", "Descrição do volume 100", "Eiichiro Oda",
                CategoriaEnum.AVENTURA, CHAVE, new BigDecimal("45.90"), new BigDecimal("45.90"), 3,
                new BigDecimal("2"), new BigDecimal("13"), new BigDecimal("19"), new BigDecimal("0.2"), CondicaoEnum.NOVO)
                .comUrlImagem(URL_ASSINADA);
    }

    private CustomUserDetails funcionario() {
        return new CustomUserDetails(1L, "admin", "x", List.of(new SimpleGrantedAuthority("ROLE_PRODUTO_WRITE")),
                TipoConta.FUNCIONARIO, true);
    }

    // ---- Formulário ----

    @Test
    void formularioNovoTemSeletorDeArquivoChaveOcultaEScript() throws Exception {
        String pagina = mvc.perform(get("/web/produtos/novo"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertThat(pagina).contains("type=\"file\"", "accept=\"image/png,image/jpeg,image/webp\"",
                "data-imagem-produto", "/assets/produto-imagem.js");
        assertThat(pagina).containsPattern("<input[^>]*type=\"hidden\"[^>]*name=\"enderecoImagem\"");
        assertThat(pagina).doesNotContain("placeholder=\"http://...\"");
    }

    @Test
    void formularioDeEdicaoMostraAImagemAtualEMantemAChave() throws Exception {
        when(controller.findById(7L)).thenReturn(produtoComImagem());

        String pagina = mvc.perform(get("/web/produtos/7/editar"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertThat(pagina).contains("value=\"" + CHAVE + "\"");
        assertThat(pagina).contains("src=\"" + URL_ASSINADA.replace("&", "&amp;") + "\"");
    }

    @Test
    void estoqueEDigitadoSoNoCadastroENaEdicaoLevaATelaDeEstoque() throws Exception {
        when(controller.findById(7L)).thenReturn(produtoComImagem());

        String novo = mvc.perform(get("/web/produtos/novo")).andReturn().getResponse().getContentAsString();
        String edicao = mvc.perform(get("/web/produtos/7/editar")).andReturn().getResponse().getContentAsString();

        assertThat(novo).containsPattern("<input type=\"number\"[^>]*name=\"estoque\"");
        assertThat(edicao).doesNotContainPattern("<input type=\"number\"[^>]*name=\"estoque\"")
                .contains("href=\"/web/produtos/estoque/editar?busca=One%20Piece%20Volume%20100\"");
    }

    // ---- Exibição ----

    @Test
    void listagemExibeAImagemPelaUrlAssinadaENaoPelaChave() throws Exception {
        when(controller.pesquisar(FiltroProduto.vazio(), 0, 10)).thenReturn(ResultadoPesquisa.de(new Page<>(1, 0, List.of(produtoComImagem()))));

        String pagina = mvc.perform(get("/web/produtos"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertThat(pagina).contains("src=\"" + URL_ASSINADA + "\"");
        assertThat(pagina).doesNotContain("src=\"" + CHAVE + "\"");
    }

    @Test
    void detalheExibeAImagemPelaUrlAssinada() throws Exception {
        when(controller.findById(7L)).thenReturn(produtoComImagem());

        String pagina = mvc.perform(get("/web/produtos/7"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertThat(pagina).contains("src=\"" + URL_ASSINADA + "\"");
    }

    // ---- URL de upload para o formulário ----

    @Test
    void urlDeUploadDevolveChaveEUrlEmJson() throws Exception {
        when(controller.gerarUrlPreAssinadaUpload("image/png")).thenReturn(new UploadImagemProdutoOutDto(CHAVE, URL_ASSINADA));

        mvc.perform(post("/web/produtos/imagem/upload-url")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"content_type\":\"image/png\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.key").value(CHAVE))
                .andExpect(jsonPath("$.url").value(URL_ASSINADA));
    }

    @Test
    void urlDeUploadComFormatoNaoSuportadoResponde400ComAMensagem() throws Exception {
        when(controller.gerarUrlPreAssinadaUpload("image/gif"))
                .thenThrow(new RegraDeNegocioException("Formato de imagem não suportado. Use PNG, JPEG ou WEBP."));

        mvc.perform(post("/web/produtos/imagem/upload-url")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"content_type\":\"image/gif\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Formato de imagem não suportado. Use PNG, JPEG ou WEBP."));
    }

    @Test
    void urlDeUploadComArmazenamentoForaResponde502ComAMensagem() throws Exception {
        when(controller.gerarUrlPreAssinadaUpload("image/png"))
                .thenThrow(new ArmazenamentoArquivoException("Armazenamento de imagens não configurado. Avise o suporte."));

        mvc.perform(post("/web/produtos/imagem/upload-url")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"content_type\":\"image/png\"}"))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.message").value("Armazenamento de imagens não configurado. Avise o suporte."));
    }

    // ---- Salvar ----

    @Test
    void salvarComImagemNaoEnviadaVoltaAoFormularioComAMensagemDoDominio() throws Exception {
        when(controller.create(any())).thenThrow(
                new RegraDeNegocioException("A imagem do produto ainda não foi enviada. Selecione a imagem novamente."));

        // Sem os filtros (addFilters = false) o principal do @AuthenticationPrincipal vem do contexto de teste
        CustomUserDetails funcionario = funcionario();
        TestSecurityContextHolder.setAuthentication(
                new UsernamePasswordAuthenticationToken(funcionario, null, funcionario.getAuthorities()));

        mvc.perform(post("/web/produtos/save")
                        .param("nome", "One Piece Volume 100").param("enderecoImagem", CHAVE))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/web/produtos/novo"))
                .andExpect(flash().attribute("erroGeral", "A imagem do produto ainda não foi enviada. Selecione a imagem novamente."));
    }

    // ---- Desativação ("excluir") ----

    @Test
    void detalheDoProdutoOfereceDesativarEmVezDeExcluir() throws Exception {
        when(controller.findById(7L)).thenReturn(produtoComImagem());

        String pagina = mvc.perform(get("/web/produtos/7").locale(new java.util.Locale("pt", "BR")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertThat(pagina).contains("Desativar").doesNotContain(">Excluir<").doesNotContain("não pode ser desfeita");
    }

    @Test
    @WithMockUser(roles = "ENDERECO_MANAGE")
    void produtoDesativadoApareceComoIndisponivelESemCompra() throws Exception {
        when(controller.findById(7L)).thenReturn(produtoComImagem().comAtivo(false));

        String pagina = mvc.perform(get("/web/produtos/7"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertThat(pagina).contains("Produto indisponível").doesNotContain("/web/conta/carrinho/adicionar");
    }

    @Test
    @WithMockUser(roles = "ENDERECO_MANAGE")
    void produtoAtivoContinuaComCompra() throws Exception {
        when(controller.findById(7L)).thenReturn(produtoComImagem());

        String pagina = mvc.perform(get("/web/produtos/7"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertThat(pagina).contains("/web/conta/carrinho/adicionar").doesNotContain("Produto indisponível");
    }

    @Test
    void desativarAvisaQueOProdutoFoiDesativado() throws Exception {
        mvc.perform(post("/web/produtos/7/excluir"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/web/produtos"))
                .andExpect(flash().attribute("successMessage", "Produto desativado. Os pedidos que já o têm não mudam."));
    }

    // ---- Reativação ----

    @Test
    void listaDeDesativadosMostraOsProdutosComBotaoReativar() throws Exception {
        when(controller.listarDesativados(FiltroProduto.vazio(), 0, 10)).thenReturn(ResultadoPesquisa.de(new Page<>(1, 0, List.of(produtoComImagem().comAtivo(false)))));

        String pagina = mvc.perform(get("/web/produtos/desativados"))
                .andExpect(status().isOk())
                .andExpect(view().name("produtos-desativados"))
                .andReturn().getResponse().getContentAsString();

        assertThat(pagina).contains("One Piece Volume 100", "/web/produtos/7/reativar", "Reativar");
    }

    @Test
    void listaDeDesativadosVaziaAvisaQueNaoHaNenhum() throws Exception {
        when(controller.listarDesativados(FiltroProduto.vazio(), 0, 10)).thenReturn(ResultadoPesquisa.de(new Page<>(0, 0, List.of())));

        String pagina = mvc.perform(get("/web/produtos/desativados"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertThat(pagina).contains("Nenhum produto desativado");
    }

    @Test
    void reativarVoltaParaOsDesativadosComAviso() throws Exception {
        mvc.perform(post("/web/produtos/7/reativar"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/web/produtos/desativados"))
                .andExpect(flash().attribute("successMessage", "Produto reativado. Ele voltou para a loja."));

        org.mockito.Mockito.verify(controller).reativar(7L);
    }

    @Test
    void reativarProdutoInexistenteAvisaOErro() throws Exception {
        org.mockito.Mockito.doThrow(new br.com.fiap.rei_dos_piratas.domain.exceptions.ResourceNotFoundException(
                "Não foi possível encontrar um produto com o id 99")).when(controller).reativar(99L);

        mvc.perform(post("/web/produtos/99/reativar"))
                .andExpect(redirectedUrl("/web/produtos/desativados"))
                .andExpect(flash().attribute("errorMessage", "Não foi possível encontrar um produto com o id 99"));
    }

    @Test
    void detalheDeProdutoDesativadoOfereceReativarAoFuncionario() throws Exception {
        when(controller.findById(7L)).thenReturn(produtoComImagem().comAtivo(false));

        String pagina = mvc.perform(get("/web/produtos/7").locale(new java.util.Locale("pt", "BR")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertThat(pagina).contains("/web/produtos/7/reativar").doesNotContain("id=\"btnExcluir\"");
    }

    @Test
    void vitrineMostraOLinkDosDesativadosAoFuncionario() throws Exception {
        when(controller.pesquisar(FiltroProduto.vazio(), 0, 10)).thenReturn(ResultadoPesquisa.de(new Page<>(1, 0, List.of(produtoComImagem()))));

        String pagina = mvc.perform(get("/web/produtos"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertThat(pagina).contains("/web/produtos/desativados");
    }

    // ---- Perfil fiscal no formulário ----

    private br.com.fiap.rei_dos_piratas.interfaces.dto.fiscal.InformacaoFiscalOutDto perfil(long id, String nome) {
        return new br.com.fiap.rei_dos_piratas.interfaces.dto.fiscal.InformacaoFiscalOutDto(id, nome, null, null, null,
                null, null, null, null, null, null, null);
    }

    @Test
    void formularioNovoOfereceOsPerfisFiscais() throws Exception {
        when(informacoesFiscais.listarTodos()).thenReturn(List.of(perfil(1L, "Padrão Shopee"), perfil(2L, "Mangá imune")));

        String pagina = mvc.perform(get("/web/produtos/novo"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertThat(pagina).contains("name=\"informacaoFiscalId\"", "Padrão Shopee", "Mangá imune",
                "/web/informacoes-fiscais");
    }

    @Test
    void formularioDeEdicaoMarcaOPerfilDoProduto() throws Exception {
        when(informacoesFiscais.listarTodos()).thenReturn(List.of(perfil(1L, "Padrão Shopee"), perfil(2L, "Mangá imune")));
        when(controller.findById(7L)).thenReturn(produtoComImagem().comInformacaoFiscal(2L, "Mangá imune"));

        String pagina = mvc.perform(get("/web/produtos/7/editar"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertThat(pagina).containsPattern("<option value=\"2\" selected=\"selected\"");
    }

    @Test
    void detalheMostraOPerfilFiscalAoFuncionario() throws Exception {
        when(controller.findById(7L)).thenReturn(produtoComImagem().comInformacaoFiscal(1L, "Padrão Shopee"));

        String pagina = mvc.perform(get("/web/produtos/7"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertThat(pagina).contains("Perfil fiscal", "Padrão Shopee");
    }

    // ---- Pesquisa na vitrine ----

    private static final java.util.Locale PT_BR = new java.util.Locale("pt", "BR");

    private static final FiltroProduto FILTRO = new FiltroProduto("one & piece", "oda", "AVENTURA",
            new BigDecimal("20"), new BigDecimal("80.50"), OrdenacaoProdutoEnum.PRECO, DirecaoOrdenacaoEnum.DESC);

    private static org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder pesquisaCompleta() {
        return get("/web/produtos").locale(PT_BR).param("busca", "one & piece").param("autor", "oda")
                .param("genero", "AVENTURA").param("precoMin", "20").param("precoMax", "80.50")
                .param("ordenarPor", "PRECO").param("direcao", "DESC");
    }

    private String pagina(org.springframework.test.web.servlet.RequestBuilder pedido) throws Exception {
        return mvc.perform(pedido).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    private void generosCadastrados() {
        when(controller.listarGeneros()).thenReturn(List.of(new GeneroOutDto("ACAO", "Ação"), new GeneroOutDto("AVENTURA", "Aventura")));
    }

    @Test
    void pesquisaMantemOsCamposPreenchidos() throws Exception {
        generosCadastrados();
        when(controller.pesquisar(FILTRO, 0, 10)).thenReturn(ResultadoPesquisa.de(new Page<>(1, 0, List.of(produtoComImagem()))));

        String pagina = pagina(pesquisaCompleta());

        assertThat(pagina).contains("One Piece Volume 100", "value=\"one &amp; piece\"", "value=\"oda\"", "value=\"80.50\"");
        assertThat(pagina).containsPattern("name=\"genero\"[^>]*value=\"AVENTURA\"[^>]*checked=\"checked\"")
                .containsPattern("<option value=\"PRECO\" selected=\"selected\"")
                .containsPattern("<option value=\"DESC\" selected=\"selected\"");
    }

    @Test
    void paginacaoPreservaOsFiltrosEEscapaOsValores() throws Exception {
        when(controller.pesquisar(FILTRO, 1, 10)).thenReturn(ResultadoPesquisa.de(new Page<>(3, 1, List.of(produtoComImagem()))));

        String pagina = pagina(pesquisaCompleta().param("pageNumber", "1"));

        String filtros = "/web/produtos?busca=one%20%26%20piece&amp;autor=oda&amp;genero=AVENTURA&amp;precoMin=20"
                + "&amp;precoMax=80.50&amp;ordenarPor=PRECO&amp;direcao=DESC&amp;pageSize=10&amp;pageNumber=";
        assertThat(pagina).contains("href=\"" + filtros + "0\"", "href=\"" + filtros + "2\"");
    }

    @Test
    void paginacaoSemFiltroNaoLevaParametroVazio() throws Exception {
        when(controller.pesquisar(FiltroProduto.vazio(), 0, 10)).thenReturn(ResultadoPesquisa.de(new Page<>(2, 0, List.of(produtoComImagem()))));

        // O formulário manda os campos em branco
        String pagina = pagina(get("/web/produtos").param("busca", "").param("genero", "").param("precoMin", "")
                .param("ordenarPor", "").param("direcao", ""));

        assertThat(pagina).contains("href=\"/web/produtos?pageSize=10&amp;pageNumber=1\"");
    }

    @Test
    void pesquisaSemResultadoAvisaEMantemOFormulario() throws Exception {
        when(controller.pesquisar(FILTRO, 0, 10)).thenReturn(ResultadoPesquisa.de(new Page<>(0, 0, List.of())));

        String pagina = pagina(pesquisaCompleta());

        assertThat(pagina).contains("Nenhum produto encontrado", "value=\"oda\"", "Limpar filtros")
                .doesNotContain("Nenhum produto cadastrado");
    }

    @Test
    void cabecalhoTemABarraDePesquisaComOBotaoDeFiltros() throws Exception {
        generosCadastrados();
        when(controller.findById(7L)).thenReturn(produtoComImagem());

        // Fora da vitrine também: a barra é do cabeçalho
        String cabecalho = pagina(get("/web/produtos/7").locale(PT_BR)).split("</header>")[0];

        assertThat(cabecalho).contains("role=\"search\"", "action=\"/web/produtos\"", "name=\"busca\"", "<summary", "Filtros",
                "name=\"autor\"", "name=\"precoMin\"", "name=\"precoMax\"", "name=\"condicao\"", "name=\"emPromocao\"",
                "name=\"emEstoque\"", "name=\"ordenarPor\"", "name=\"direcao\"", "value=\"AVENTURA\"", "/assets/pesquisa.js");
        assertThat(cabecalho).doesNotContainPattern("<details[^>]* open");
    }

    @Test
    void barraDePesquisaTemAListaDeSugestoesFechada() throws Exception {
        String pagina = pagina(get("/web/produtos/novo").locale(PT_BR));

        assertThat(pagina).containsPattern("<input[^>]*id=\"pesquisa-busca\"[^>]*data-sugerir-titulo")
                .containsPattern("<input[^>]*id=\"pesquisa-busca\"[^>]*aria-controls=\"pesquisa-titulos\"")
                .containsPattern("<ul[^>]*id=\"pesquisa-titulos\"[^>]* hidden")
                .containsPattern("<ul[^>]*id=\"pesquisa-titulos\"[^>]*aria-label=\"Títulos sugeridos\"");
    }

    private static final SerieOutDto SERIE = new SerieOutDto(5L, "One Piece");

    @Test
    void formularioTemSerieOpcionalEVolume() throws Exception {
        when(series.listar()).thenReturn(List.of(new SerieOutDto(4L, "Bleach"), SERIE));
        when(controller.findById(7L)).thenReturn(produtoComImagem().comSerie(SERIE, 100));

        assertThat(pagina(get("/web/produtos/7/editar"))).contains("Sem série", "Bleach", "/web/produtos/series/editar")
                .containsPattern("<option value=\"5\" selected=\"selected\"")
                .containsPattern("<input[^>]*name=\"numeroVolume\"[^>]*value=\"100\"");
    }

    @Test
    void salvarLevaSerieEVolume() throws Exception {
        CustomUserDetails funcionario = funcionario();
        TestSecurityContextHolder.setAuthentication(
                new UsernamePasswordAuthenticationToken(funcionario, null, funcionario.getAuthorities()));

        mvc.perform(post("/web/produtos/save").param("id", "7").param("nome", "One Piece Volume 100")
                .param("estoque", "1").param("serieId", "5").param("numeroVolume", "100"));
        mvc.perform(post("/web/produtos/save").param("id", "7").param("nome", "One Piece Volume 100")
                .param("estoque", "1").param("serieId", "0").param("numeroVolume", ""));

        var enviados = org.mockito.ArgumentCaptor.forClass(br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.ProdutoInDto.class);
        org.mockito.Mockito.verify(controller, org.mockito.Mockito.times(2)).update(enviados.capture());
        assertThat(enviados.getAllValues()).extracting("serieId").containsExactly(5L, 0L);
        assertThat(enviados.getAllValues()).extracting("numeroVolume").containsExactly(100, null);
    }

    @Test
    @WithAnonymousUser
    void visitanteNaoVeAcoesDeFuncionarioNoDetalhe() throws Exception {
        semAcoesDeFuncionarioNoDetalhe();
    }

    @Test
    @WithMockUser(roles = "ENDERECO_MANAGE")
    void clienteNaoVeAcoesDeFuncionarioNoDetalhe() throws Exception {
        semAcoesDeFuncionarioNoDetalhe();
    }

    private void semAcoesDeFuncionarioNoDetalhe() throws Exception {
        for (boolean ativo : new boolean[]{true, false}) {
            when(controller.findById(7L)).thenReturn(produtoComImagem().comAtivo(ativo));

            assertThat(pagina(get("/web/produtos/7"))).contains("One Piece Volume 100")
                    .doesNotContain("/web/produtos/7/editar", "/web/produtos/7/excluir", "/web/produtos/7/reativar", "btnExcluir");
        }
    }

    @Test
    void funcionarioVeEditarEDesativarNoDetalhe() throws Exception {
        when(controller.findById(7L)).thenReturn(produtoComImagem());

        assertThat(pagina(get("/web/produtos/7")))
                .contains("/web/produtos/7/editar", "/web/produtos/7/excluir", "id=\"btnExcluir\"").doesNotContain("sec:authorize");
    }

    @Test
    void detalheTemOLinkDaSerie() throws Exception {
        when(controller.findById(7L)).thenReturn(produtoComImagem().comSerie(SERIE, 100));

        assertThat(pagina(get("/web/produtos/7").locale(PT_BR))).contains("href=\"/web/produtos?serie=5\"", "One Piece, volume 100");
    }

    @Test
    void vitrineDaSerieMostraONomeEMantemOFiltro() throws Exception {
        when(series.listar()).thenReturn(List.of(SERIE));
        FiltroProduto filtro = new FiltroProduto(null, null, null, null, null, null, false, false, null, null, 5L);
        when(controller.pesquisar(filtro, 0, 10)).thenReturn(ResultadoPesquisa.de(new Page<>(2, 0, List.of(produtoComImagem()), 11L)));

        String pagina = pagina(get("/web/produtos").locale(PT_BR).param("serie", "5"));

        assertThat(pagina).contains("Série: One Piece", "href=\"/web/produtos?serie=5&amp;pageSize=10&amp;pageNumber=1\"")
                // No menu de filtros, para dar para tirar
                .containsPattern("<input type=\"checkbox\" name=\"serie\" value=\"5\" checked")
                .containsPattern("data-filtros-ativos[^>]*>1<");
    }

    @Test
    void vitrineNaoRepeteOFormularioDoCabecalho() throws Exception {
        when(controller.pesquisar(FiltroProduto.vazio(), 0, 10)).thenReturn(ResultadoPesquisa.de(new Page<>(1, 0, List.of(produtoComImagem()), 1L)));

        assertThat(pagina(get("/web/produtos")).split("role=\"search\"")).hasSize(2);
    }

    @Test
    void filtrosNovosChegamAoControllerEVoltamMarcadosNosLinks() throws Exception {
        generosCadastrados();
        FiltroProduto filtro = new FiltroProduto(null, null, List.of("ACAO", "AVENTURA"), null, null, CondicaoEnum.USADO, true, true, null, null);
        when(controller.pesquisar(filtro, 0, 10)).thenReturn(ResultadoPesquisa.de(new Page<>(2, 0, List.of(produtoComImagem()), 11L)));

        String pagina = pagina(get("/web/produtos").locale(PT_BR).param("genero", "ACAO", "AVENTURA").param("condicao", "USADO")
                .param("emPromocao", "true").param("emEstoque", "true"));

        assertThat(pagina).contains("href=\"/web/produtos?genero=ACAO&amp;genero=AVENTURA&amp;condicao=USADO&amp;emPromocao=true"
                + "&amp;emEstoque=true&amp;pageSize=10&amp;pageNumber=1\"", "11 produtos");
        assertThat(pagina).containsPattern("name=\"emPromocao\"[^>]*checked").containsPattern("name=\"emEstoque\"[^>]*checked")
                .containsPattern("<option value=\"USADO\" selected=\"selected\"")
                // Quantos filtros estão ligados, no botão
                .containsPattern("data-filtros-ativos[^>]*>5<");
    }

    @Test
    void grafiaParecidaAvisaQueNaoAchouOTextoExato() throws Exception {
        when(controller.pesquisar(any(), org.mockito.ArgumentMatchers.anyInt(), org.mockito.ArgumentMatchers.anyInt()))
                .thenReturn(new ResultadoPesquisa<>(new Page<>(1, 0, List.of(produtoComImagem()), 1L), true));

        assertThat(pagina(get("/web/produtos").locale(PT_BR).param("busca", "one peace"))).contains("resultados parecidos", "1 produto<");
    }

    @Test
    void erroNoFiltroFicaVisivelComOMenuFechado() throws Exception {
        // Aberto, o menu cobriria a mensagem
        assertThat(pagina(get("/web/produtos").locale(PT_BR).param("precoMin", "abc"))).contains("role=\"alert\"")
                .doesNotContainPattern("<details[^>]* open");
    }

    @Test
    void desativadosTemPesquisaPropriaEAPaginacaoMantemOFiltro() throws Exception {
        generosCadastrados();
        FiltroProduto filtro = new FiltroProduto("one & piece", null, "ACAO", null, null, OrdenacaoProdutoEnum.AUTOR, null);
        when(controller.listarDesativados(filtro, 0, 10)).thenReturn(ResultadoPesquisa.de(new Page<>(2, 0, List.of(produtoComImagem().comAtivo(false)), 12L)));

        String pagina = pagina(get("/web/produtos/desativados").locale(PT_BR).param("busca", "one & piece").param("genero", "ACAO")
                .param("ordenarPor", "AUTOR").param("direcao", "ASC"));

        assertThat(pagina).contains("href=\"/web/produtos/desativados?busca=one%20%26%20piece&amp;genero=ACAO&amp;ordenarPor=AUTOR"
                + "&amp;direcao=ASC&amp;pageSize=10&amp;pageNumber=1\"", "action=\"/web/produtos/desativados\"");
    }

    @Test
    void filtroInvalidoNosDesativadosMostraOErro() throws Exception {
        when(controller.listarDesativados(any(), org.mockito.ArgumentMatchers.anyInt(), org.mockito.ArgumentMatchers.anyInt()))
                .thenThrow(new br.com.fiap.rei_dos_piratas.domain.exceptions.ValidacaoException(
                        java.util.Map.of("busca", "A busca deve ter entre 2 e 100 caracteres")));

        assertThat(pagina(get("/web/produtos/desativados").param("busca", "a"))).contains("A busca deve ter entre 2 e 100 caracteres");
    }

    @Test
    void formularioDoProdutoSugereAutores() throws Exception {
        assertThat(pagina(get("/web/produtos/novo"))).containsPattern("<input[^>]*id=\"autor\"[^>]*data-sugerir-autor");
    }

    @Test
    void lojaSemProdutosContinuaComATelaDeVazio() throws Exception {
        when(controller.pesquisar(FiltroProduto.vazio(), 0, 10)).thenReturn(ResultadoPesquisa.de(new Page<>(0, 0, List.of())));

        mvc.perform(get("/web/produtos")).andExpect(status().isOk()).andExpect(view().name("produtos-vazio"));
    }

    @Test
    void filtroRecusadoPeloDominioMostraAMensagemNaTela() throws Exception {
        when(controller.pesquisar(any(), org.mockito.ArgumentMatchers.anyInt(), org.mockito.ArgumentMatchers.anyInt()))
                .thenThrow(new br.com.fiap.rei_dos_piratas.domain.exceptions.ValidacaoException(
                        java.util.Map.of("busca", "A busca deve ter entre 2 e 100 caracteres")));

        String pagina = pagina(get("/web/produtos").locale(PT_BR).param("busca", "a"));

        assertThat(pagina).contains("A busca deve ter entre 2 e 100 caracteres", "value=\"a\"")
                .doesNotContain("Nenhum produto encontrado");
    }

    @Test
    void filtroComTipoInvalidoAvisaOCampoSemConsultar() throws Exception {
        String pagina = pagina(get("/web/produtos").locale(PT_BR).param("precoMin", "abc").param("ordenarPor", "xyz"));

        assertThat(pagina).contains("Valor inválido no filtro: Preço mínimo", "Valor inválido no filtro: Ordenar por");
        org.mockito.Mockito.verify(controller, org.mockito.Mockito.never())
                .pesquisar(any(), org.mockito.ArgumentMatchers.anyInt(), org.mockito.ArgumentMatchers.anyInt());
    }

    @Test
    void textoDaBuscaNaoViraHtml() throws Exception {
        when(controller.pesquisar(any(), org.mockito.ArgumentMatchers.anyInt(), org.mockito.ArgumentMatchers.anyInt()))
                .thenReturn(ResultadoPesquisa.de(new Page<>(0, 0, List.of())));

        assertThat(pagina(get("/web/produtos").param("busca", "\"><script>alert(1)</script>")))
                .doesNotContain("<script>alert(1)");
    }

    // ---- Gêneros no formulário e no detalhe ----

    @Test
    void formularioDeEdicaoMarcaOsGenerosDoProduto() throws Exception {
        generosCadastrados();
        when(controller.findById(7L)).thenReturn(produtoComImagem().comGeneros(List.of(new GeneroOutDto("ACAO", "Ação"))));

        String pagina = pagina(get("/web/produtos/7/editar"));

        assertThat(pagina).containsPattern("<input[^>]*name=\"generos\"[^>]*value=\"ACAO\"[^>]*checked=\"checked\"")
                .doesNotContainPattern("<input[^>]*name=\"generos\"[^>]*value=\"AVENTURA\"[^>]*checked")
                // Marcador do Spring: desmarcar tudo chega como lista vazia, e não como "não informado"
                .contains("name=\"_generos\"");
    }

    @Test
    void salvarEnviaOsGenerosEscolhidosEDistingueTudoDesmarcado() throws Exception {
        CustomUserDetails funcionario = funcionario();
        TestSecurityContextHolder.setAuthentication(
                new UsernamePasswordAuthenticationToken(funcionario, null, funcionario.getAuthorities()));

        mvc.perform(post("/web/produtos/save").param("generos", "ACAO", "DRAMA").param("_generos", "on"));
        mvc.perform(post("/web/produtos/save").param("_generos", "on"));

        var enviados = org.mockito.ArgumentCaptor.forClass(br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.ProdutoInDto.class);
        org.mockito.Mockito.verify(controller, org.mockito.Mockito.times(2)).create(enviados.capture());
        assertThat(enviados.getAllValues().get(0).generos()).containsExactly("ACAO", "DRAMA");
        assertThat(enviados.getAllValues().get(1).generos()).isEmpty();
    }

    @Test
    void vitrineEDetalheMostramOsGeneros() throws Exception {
        ProdutoOutDto produto = produtoComImagem()
                .comGeneros(List.of(new GeneroOutDto("ACAO", "Ação"), new GeneroOutDto("AVENTURA", "Aventura")));
        when(controller.pesquisar(FiltroProduto.vazio(), 0, 10)).thenReturn(ResultadoPesquisa.de(new Page<>(1, 0, List.of(produto))));
        when(controller.findById(7L)).thenReturn(produto);

        assertThat(pagina(get("/web/produtos"))).contains("Ação, Aventura");
        assertThat(pagina(get("/web/produtos/7"))).contains("Ação, Aventura");
    }
}
