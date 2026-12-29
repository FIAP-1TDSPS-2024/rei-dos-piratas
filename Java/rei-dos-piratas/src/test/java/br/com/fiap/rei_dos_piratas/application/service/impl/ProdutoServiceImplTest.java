package br.com.fiap.rei_dos_piratas.application.service.impl;

import br.com.fiap.rei_dos_piratas.domain.repository.SerieRepository;
import br.com.fiap.rei_dos_piratas.domain.entity.Serie;
import br.com.fiap.rei_dos_piratas.domain.entity.SugestaoPesquisa;
import br.com.fiap.rei_dos_piratas.application.service.ProdutoService;
import br.com.fiap.rei_dos_piratas.application.service.UrlUploadGerada;
import br.com.fiap.rei_dos_piratas.domain.Enum.CategoriaEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.CondicaoEnum;
import br.com.fiap.rei_dos_piratas.domain.entity.FiltroProduto;
import br.com.fiap.rei_dos_piratas.domain.entity.Funcionario;
import br.com.fiap.rei_dos_piratas.domain.entity.Genero;
import br.com.fiap.rei_dos_piratas.domain.entity.Page;
import br.com.fiap.rei_dos_piratas.domain.entity.Paginacao;
import br.com.fiap.rei_dos_piratas.domain.entity.Perfil;
import br.com.fiap.rei_dos_piratas.domain.entity.Produto;
import br.com.fiap.rei_dos_piratas.domain.entity.ResultadoPesquisa;
import br.com.fiap.rei_dos_piratas.domain.entity.fiscal.*;
import br.com.fiap.rei_dos_piratas.domain.exceptions.ArmazenamentoArquivoException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.ResourceNotFoundException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.ValidacaoException;
import br.com.fiap.rei_dos_piratas.domain.gateway.GatewayArquivo;
import br.com.fiap.rei_dos_piratas.domain.entity.DimensoesImagem;
import br.com.fiap.rei_dos_piratas.domain.entity.EnderecoPublicoImagens;
import br.com.fiap.rei_dos_piratas.domain.repository.GeneroRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.InformacaoFiscalRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.ProdutoRepository;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.net.URL;
import java.time.Duration;
import java.util.Optional;
import java.time.LocalDate;
import java.util.List;
import java.util.NoSuchElementException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class ProdutoServiceImplTest {

    private static final String CHAVE_IMAGEM = "produtos/3f2b9c1e-8d4a-4b6f-9e2a-1c5d7e9f0a1b/imagem.jpg";

    private ProdutoService produtoService;
    private ProdutoRepository produtoRepository;
    private Validator validator;
    private GatewayArquivo gatewayArquivo;
    private GeneroRepository generoRepository;
    private SerieRepository serieRepository;
    private static final Serie NARUTO = new Serie(5L, "Naruto");
    private InformacaoFiscalRepository informacaoFiscalRepository;

    @BeforeEach
    void setUp() {
        this.produtoRepository = mock(ProdutoRepository.class);
        this.gatewayArquivo = mock(GatewayArquivo.class);
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            this.validator = factory.getValidator();
        }
        // Imagem já enviada ao S3, salvo quando o teste diz o contrário
        when(gatewayArquivo.existe(anyString())).thenReturn(true);
        when(gatewayArquivo.dimensoesDaImagem(anyString())).thenReturn(Optional.of(new DimensoesImagem(500, 500)));
        this.serieRepository = mock(SerieRepository.class);
        when(serieRepository.listAll()).thenReturn(List.of(NARUTO));
        this.generoRepository = mock(GeneroRepository.class);
        when(generoRepository.listAll()).thenReturn(java.util.Arrays.stream(CategoriaEnum.values())
                .map(categoria -> new Genero((long) categoria.ordinal() + 1, categoria.name(), categoria.name())).toList());
        this.informacaoFiscalRepository = mock(InformacaoFiscalRepository.class);
        when(informacaoFiscalRepository.findById(1L)).thenReturn(perfilShopee());
        this.produtoService = new ProdutoServiceImpl(produtoRepository, validator, gatewayArquivo, informacaoFiscalRepository, generoRepository, serieRepository,
                new EnderecoPublicoImagens("https://imagens.exemplo.com"));
    }

    private Funcionario criarFuncionario() {
        return new Funcionario(
                "admin",
                1L,
                "Admin User",
                "admin@example.com",
                "senha123",
                true,
                LocalDate.now(),
                new Perfil(1L, "ADMIN", "Perfil de administrador", null),
                null,
                BigDecimal.valueOf(1000.00));
    }

    /** Perfil fiscal que a loja usa hoje (todo produto precisa de um). */
    private static InformacaoFiscal perfilShopee() {
        return new InformacaoFiscal(1L, "Padrão Shopee", null,
                new Ncm(49030000L, "Álbuns infantis", null), new OrigemMercadoria(0L, "Nacional", null),
                new Cfop(5102L, "Venda", null), new Cfop(6102L, "Venda", null),
                new Csosn(102L, "Sem permissão de crédito", null), new UnidadeComercial(1L, "UN", "Unidade", null),
                new CstPisCofins(49L, "Outras saídas", null), new CstPisCofins(49L, "Outras saídas", null), null);
    }

    private Produto criarProduto(Long id, String nome, String autor, String categoria, int estoque, BigDecimal preco) {
        Produto produto = new Produto(
                id,
                nome,
                "Descrição do produto " + nome,
                autor,
                CategoriaEnum.valueOf(categoria),
                CHAVE_IMAGEM,
                preco,
                preco,
                estoque,
                BigDecimal.valueOf(20),
                BigDecimal.valueOf(15),
                BigDecimal.valueOf(0.2),
                BigDecimal.valueOf(0.3),
                CondicaoEnum.NOVO,
                criarFuncionario());
        produto.setInformacaoFiscal(perfilShopee());
        produto.setInformacaoFiscal(perfilShopee());
        return produto;
    }

    @Test
    void findById_DeveRetornarProdutoQuandoExistir() {
        // Arrange
        Produto produto = criarProduto(1L, "Produto Teste", "Jonas Oliveira", "ACAO", 10, BigDecimal.valueOf(100));
        when(produtoRepository.findById(1L)).thenReturn(produto);

        // Act
        Produto resultado = produtoService.findById(1L);

        // Assert
        verify(produtoRepository, times(1)).findById(1L);
        assertThat(resultado).isEqualTo(produto);
        assertThat(resultado.getId()).isEqualTo(1L);
        assertThat(resultado.getNome()).isEqualTo("Produto Teste");
        assertThat(resultado.getEstoque()).isEqualTo(10);
        assertThat(resultado.getPreco()).isEqualTo(BigDecimal.valueOf(100));
    }

    @Test
    void findById_DeveLancarExcecaoQuandoNaoExistir() {
        // Arrange
        when(produtoRepository.findById(999L)).thenThrow(new NoSuchElementException());

        // Act & Assert
        assertThatThrownBy(() -> produtoService.findById(999L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Não foi possível encontrar um produto com o id 999");

        verify(produtoRepository, times(1)).findById(999L);
    }

    @Test
    void gerarUrlPreAssinadaUpload_DeveRetornarKeyEUrlParaEnvioDiretoAoS3() throws Exception {
        URL urlAssinada = new URL("https://exemplo.com/capa.png?assinatura=temporaria");
        when(gatewayArquivo.gerarUrlPreAssinadaUpload(anyString(), anyString(), eq(Duration.ofMinutes(5))))
                .thenReturn(urlAssinada);

        UrlUploadGerada resultado = produtoService.gerarUrlPreAssinadaUpload("image/png");

        assertThat(resultado.url()).isEqualTo(urlAssinada.toString());
        assertThat(resultado.key()).startsWith("produtos/").endsWith(".png");
        verify(gatewayArquivo).gerarUrlPreAssinadaUpload(eq(resultado.key()), eq("image/png"), eq(Duration.ofMinutes(5)));
    }

    @Test
    void urlPublicaDaImagem_JuntaOEnderecoBaseEAChave() {
        assertThat(produtoService.urlPublicaDaImagem(CHAVE_IMAGEM)).isEqualTo("https://imagens.exemplo.com/" + CHAVE_IMAGEM);
    }

    @Test
    void findAll_DeveRetornarPaginaDeProdutos() {
        // Arrange
        Produto produto1 = criarProduto(1L, "Produto 1", "Jonas Oliveira", "ACAO", 10, BigDecimal.valueOf(100));
        Produto produto2 = criarProduto(2L, "Produto 2", "Jonas Oliveira", "ACAO", 5, BigDecimal.valueOf(100));
        Produto produto3 = criarProduto(3L, "Produto 3", "Jonas Oliveira", "ACAO", 20, BigDecimal.valueOf(100));

        List<Produto> produtos = List.of(produto1, produto2, produto3);
        Page<Produto> page = new Page<>(1, 0, produtos);

        when(produtoRepository.pesquisar(FiltroProduto.vazio(), new Paginacao(0, 10))).thenReturn(page);

        // Act
        Page<Produto> resultado = produtoService.pesquisar(FiltroProduto.vazio(), 0, 10).pagina();

        // Assert
        verify(produtoRepository, times(1)).pesquisar(FiltroProduto.vazio(), new Paginacao(0, 10));
        assertThat(resultado.pageItems()).hasSize(3);
        assertThat(resultado.pageNumber()).isEqualTo(0);
        assertThat(resultado.numberOfPages()).isEqualTo(1);
    }

    @Test
    void findAll_DeveRetornarPaginaVaziaQuandoNaoHouverProdutos() {
        // Arrange
        Page<Produto> pageVazia = new Page<>(0, 0, List.of());
        when(produtoRepository.pesquisar(FiltroProduto.vazio(), new Paginacao(0, 10))).thenReturn(pageVazia);

        // Act
        Page<Produto> resultado = produtoService.pesquisar(FiltroProduto.vazio(), 0, 10).pagina();

        // Assert
        verify(produtoRepository, times(1)).pesquisar(FiltroProduto.vazio(), new Paginacao(0, 10));
        assertThat(resultado.pageItems()).isEmpty();
        assertThat(resultado.numberOfPages()).isEqualTo(0);
    }

    @Test
    void findAll_DeveRetornarPaginaComTamanhoDiferente() {
        // Arrange
        Produto produto1 = criarProduto(1L, "Produto 1", "Jonas Oliveira", "ACAO", 10, BigDecimal.valueOf(100));
        Produto produto2 = criarProduto(2L, "Produto 2", "Jonas Oliveira", "ACAO", 5, BigDecimal.valueOf(150));

        List<Produto> produtos = List.of(produto1, produto2);
        Page<Produto> page = new Page<>(5, 1, produtos);

        when(produtoRepository.pesquisar(FiltroProduto.vazio(), new Paginacao(1, 2))).thenReturn(page);

        // Act
        Page<Produto> resultado = produtoService.pesquisar(FiltroProduto.vazio(), 1, 2).pagina();

        // Assert
        verify(produtoRepository, times(1)).pesquisar(FiltroProduto.vazio(), new Paginacao(1, 2));
        assertThat(resultado.pageItems()).hasSize(2);
        assertThat(resultado.pageNumber()).isEqualTo(1);
        assertThat(resultado.numberOfPages()).isEqualTo(5);
    }

    @Test
    void create_DeveCriarNovoProduto() {
        // Arrange
        Produto produtoNovo = criarProduto(null, "Produto Novo", "Jonas Oliveira", "ACAO", 15, BigDecimal.valueOf(250));
        Produto produtoCriado = criarProduto(1L, "Produto Novo", "Jonas Oliveira", "ACAO", 15, BigDecimal.valueOf(250));

        when(produtoRepository.create(produtoNovo)).thenReturn(produtoCriado);

        // Act
        Produto resultado = produtoService.create(produtoNovo);

        // Assert
        verify(produtoRepository, times(1)).create(produtoNovo);
        assertThat(resultado.getId()).isEqualTo(1L);
        assertThat(resultado.getNome()).isEqualTo("Produto Novo");
        assertThat(resultado.getEstoque()).isEqualTo(15);
        assertThat(resultado.getPreco()).isEqualTo(BigDecimal.valueOf(250));
    }

    @Test
    void create_DeveCriarProdutoComCondicaoUsado() {
        // Arrange
        Funcionario funcionario = criarFuncionario();
        Produto produtoUsado = new Produto(
                null,
                "Produto Usado",
                "Descrição produto usado",
                "Jonas Oliveira",
                CategoriaEnum.AVENTURA,
                CHAVE_IMAGEM,
                BigDecimal.valueOf(80),
                BigDecimal.valueOf(80),
                3,
                BigDecimal.valueOf(20),
                BigDecimal.valueOf(15),
                BigDecimal.valueOf(0.2),
                BigDecimal.valueOf(0.3),
                CondicaoEnum.USADO,
                funcionario);
        produtoUsado.setInformacaoFiscal(perfilShopee());

        Produto produtoCriado = new Produto(
                1L,
                "Produto Usado",
                "Descrição produto usado",
                "Jonas Oliveira",
                CategoriaEnum.AVENTURA,
                CHAVE_IMAGEM,
                BigDecimal.valueOf(80),
                BigDecimal.valueOf(80),
                3,
                BigDecimal.valueOf(20),
                BigDecimal.valueOf(15),
                BigDecimal.valueOf(0.2),
                BigDecimal.valueOf(0.3),
                CondicaoEnum.USADO,
                funcionario);
        produtoCriado.setInformacaoFiscal(perfilShopee());

        when(produtoRepository.create(produtoUsado)).thenReturn(produtoCriado);

        // Act
        Produto resultado = produtoService.create(produtoUsado);

        // Assert
        verify(produtoRepository, times(1)).create(produtoUsado);
        assertThat(resultado.getId()).isEqualTo(1L);
        assertThat(resultado.getCondicao()).isEqualTo(CondicaoEnum.USADO);
    }

    @Test
    void update_DeveAtualizarProdutoExistente() {
        // Arrange
        Produto produtoAtualizado = criarProduto(1L, "Produto Atualizado","Jonas Oliveira", "ACAO",25, BigDecimal.valueOf(300));

        when(produtoRepository.update(produtoAtualizado)).thenReturn(produtoAtualizado);

        // Act
        Produto resultado = produtoService.update(produtoAtualizado);

        // Assert
        verify(produtoRepository, times(1)).update(produtoAtualizado);
        assertThat(resultado).isEqualTo(produtoAtualizado);
        assertThat(resultado.getNome()).isEqualTo("Produto Atualizado");
        assertThat(resultado.getEstoque()).isEqualTo(25);
        assertThat(resultado.getPreco()).isEqualTo(BigDecimal.valueOf(300));
    }

    @Test
    void update_DeveLancarExcecaoQuandoProdutoNaoExistir() {
        // Arrange
        Produto produtoInexistente = criarProduto(999L, "Produto Inexistente", "Jonas Oliveira", "ACAO", 10, BigDecimal.valueOf(300));

        when(produtoRepository.update(produtoInexistente)).thenReturn(null);

        // Act & Assert
        assertThatThrownBy(() -> produtoService.update(produtoInexistente))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Não foi possível encontrar um produto com o id 999")
                .hasMessageContaining("Crie um novo produto");

        verify(produtoRepository, times(1)).update(produtoInexistente);
    }

    @Test
    void update_DevolveOEstoqueGravadoENaoOInformado() {
        Produto informado = criarProduto(1L, "Produto Original", "Jonas Oliveira", "ACAO", 50, BigDecimal.valueOf(100));
        Produto gravado = criarProduto(1L, "Produto Original", "Jonas Oliveira", "ACAO", 10, BigDecimal.valueOf(100));
        when(produtoRepository.update(informado)).thenReturn(gravado);

        assertThat(produtoService.update(informado).getEstoque()).isEqualTo(10);

        verify(produtoRepository, never()).ajustarEstoque(any(), anyInt());
        verify(produtoRepository, never()).definirEstoque(any(), anyInt(), anyInt());
    }

    @Test
    void update_DeveAtualizarPreco() {
        // Arrange
        Produto produtoComPrecoAtualizado = criarProduto(1L, "Produto Teste", "Jonas Oliveira", "ACAO", 10, BigDecimal.valueOf(150));

        when(produtoRepository.update(produtoComPrecoAtualizado)).thenReturn(produtoComPrecoAtualizado);

        // Act
        Produto resultado = produtoService.update(produtoComPrecoAtualizado);

        // Assert
        verify(produtoRepository, times(1)).update(produtoComPrecoAtualizado);
        assertThat(resultado.getPreco()).isEqualTo(BigDecimal.valueOf(150));
    }

    @Test
    void update_DeveAtualizarCondicao() {
        // Arrange
        Funcionario funcionario = criarFuncionario();
        Produto produtoAtualizado = new Produto(
                1L,
                "Produto Teste",
                "Descrição atualizada",
                "Jonas Oliveira",
                CategoriaEnum.AVENTURA,
                CHAVE_IMAGEM,
                BigDecimal.valueOf(80),
                BigDecimal.valueOf(80),
                3,
                BigDecimal.valueOf(20),
                BigDecimal.valueOf(15),
                BigDecimal.valueOf(0.2),
                BigDecimal.valueOf(0.3),
                CondicaoEnum.USADO,
                funcionario);
        produtoAtualizado.setInformacaoFiscal(perfilShopee());

        when(produtoRepository.update(produtoAtualizado)).thenReturn(produtoAtualizado);

        // Act
        Produto resultado = produtoService.update(produtoAtualizado);

        // Assert
        verify(produtoRepository, times(1)).update(produtoAtualizado);
        assertThat(resultado.getCondicao()).isEqualTo(CondicaoEnum.USADO);
    }

    @Test
    void delete_DesativaOProdutoEmVezDeApagar() {
        // Arrange
        Produto produto = criarProduto(1L, "Produto Para Desativar", "Autor", "ACAO", 3, BigDecimal.TEN);
        when(produtoRepository.findById(1L)).thenReturn(produto);
        when(produtoRepository.update(any(Produto.class))).thenAnswer(inv -> inv.getArgument(0));

        // Act
        produtoService.delete(1L);

        // Assert
        ArgumentCaptor<Produto> gravado = ArgumentCaptor.forClass(Produto.class);
        verify(produtoRepository).update(gravado.capture());
        assertThat(gravado.getValue().getId()).isEqualTo(1L);
        assertThat(gravado.getValue().isAtivo()).isFalse();
    }

    @Test
    void delete_ProdutoInexistenteResponde404() {
        // Arrange
        when(produtoRepository.findById(999L)).thenThrow(new NoSuchElementException());

        // Act & Assert
        assertThatThrownBy(() -> produtoService.delete(999L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("999");
        verify(produtoRepository, never()).update(any());
    }

    @Test
    void delete_ProdutoJaDesativadoNaoEhErro() {
        // Arrange
        Produto produto = criarProduto(1L, "Produto Ja Desativado", "Autor", "ACAO", 3, BigDecimal.TEN);
        produto.desativar();
        when(produtoRepository.findById(1L)).thenReturn(produto);
        when(produtoRepository.update(any(Produto.class))).thenAnswer(inv -> inv.getArgument(0));

        // Act & Assert
        assertThatCode(() -> produtoService.delete(1L)).doesNotThrowAnyException();
    }

    @Test
    void update_NaoReativaProdutoDesativado() {
        // Arrange: o formulário não tem o campo "ativo", então o produto chega como ativo
        Produto atual = criarProduto(1L, "Produto Desativado Editado", "Autor", "ACAO", 3, BigDecimal.TEN);
        atual.desativar();
        Produto editado = criarProduto(1L, "Produto Desativado Editado", "Autor", "ACAO", 5, BigDecimal.TEN);
        when(produtoRepository.findById(1L)).thenReturn(atual);
        when(produtoRepository.update(any(Produto.class))).thenAnswer(inv -> inv.getArgument(0));

        // Act
        Produto resultado = produtoService.update(editado);

        // Assert
        assertThat(resultado.isAtivo()).isFalse();
        assertThat(resultado.getEstoque()).isEqualTo(5);
    }

    @Test
    void create_DeveCriarProdutoComEstoqueZero() {
        // Arrange
        Produto produtoSemEstoque = criarProduto(null, "Produto Sem Estoque", "Jonas Oliveira", "ACAO", 0, BigDecimal.valueOf(100));
        Produto produtoCriado = criarProduto(1L, "Produto Sem Estoque", "Jonas Oliveira", "ACAO", 0, BigDecimal.valueOf(100));

        when(produtoRepository.create(produtoSemEstoque)).thenReturn(produtoCriado);

        // Act
        Produto resultado = produtoService.create(produtoSemEstoque);

        // Assert
        verify(produtoRepository, times(1)).create(produtoSemEstoque);
        assertThat(resultado.getEstoque()).isEqualTo(0);
    }

    @Test
    void update_DeveAtualizarMultiplosCampos() {
        // Arrange
        Funcionario funcionario = criarFuncionario();
        Produto produtoAtualizado = new Produto(
                1L,
                "Nome Atualizado",
                "Nova descrição",
                "Jonas Oliveira",
                CategoriaEnum.AVENTURA,
                CHAVE_IMAGEM,
                BigDecimal.valueOf(80),
                BigDecimal.valueOf(80),
                30,
                BigDecimal.valueOf(20),
                BigDecimal.valueOf(15),
                BigDecimal.valueOf(0.2),
                BigDecimal.valueOf(0.3),
                CondicaoEnum.USADO,
                funcionario);
        produtoAtualizado.setInformacaoFiscal(perfilShopee());

        when(produtoRepository.update(produtoAtualizado)).thenReturn(produtoAtualizado);

        // Act
        Produto resultado = produtoService.update(produtoAtualizado);

        // Assert
        verify(produtoRepository, times(1)).update(produtoAtualizado);
        assertThat(resultado.getNome()).isEqualTo("Nome Atualizado");
        assertThat(resultado.getDescricao()).isEqualTo("Nova descrição");
        assertThat(resultado.getPreco()).isEqualTo(BigDecimal.valueOf(80));
        assertThat(resultado.getEstoque()).isEqualTo(30);
        assertThat(resultado.getCondicao()).isEqualTo(CondicaoEnum.USADO);
    }

    // ---- Imagem do produto (S3) ----

    @Test
    void gerarUrlPreAssinadaUpload_UsaAExtensaoEOContentTypeDoArquivo() throws Exception {
        when(gatewayArquivo.gerarUrlPreAssinadaUpload(anyString(), anyString(), any()))
                .thenReturn(new URL("https://exemplo.com/up?assinatura=1"));

        UrlUploadGerada resultado = produtoService.gerarUrlPreAssinadaUpload("image/jpeg");

        assertThat(resultado.key()).matches("produtos/[0-9a-f-]{36}/imagem[.]jpg");
        verify(gatewayArquivo).gerarUrlPreAssinadaUpload(resultado.key(), "image/jpeg", Duration.ofMinutes(5));
    }

    @Test
    void gerarUrlPreAssinadaUpload_RecusaFormatoNaoSuportadoSemChamarOS3() {
        assertThatThrownBy(() -> produtoService.gerarUrlPreAssinadaUpload("application/pdf"))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("PNG, JPEG ou WEBP");
        verify(gatewayArquivo, never()).gerarUrlPreAssinadaUpload(any(), any(), any());
    }

    @Test
    void urlPublicaDaImagem_RecusaKeyForaDasImagensDeProduto() {
        assertThatThrownBy(() -> produtoService.urlPublicaDaImagem("financeiro/relatorio.pdf"))
                .isInstanceOf(RegraDeNegocioException.class);
        assertThatThrownBy(() -> produtoService.urlPublicaDaImagem(null))
                .isInstanceOf(RegraDeNegocioException.class);
    }

    @Test
    void urlDaImagem_EhAUrlPublicaDaChaveSemChamarOS3() {
        assertThat(produtoService.urlDaImagem(CHAVE_IMAGEM)).isEqualTo("https://imagens.exemplo.com/" + CHAVE_IMAGEM);
        verifyNoInteractions(gatewayArquivo);
    }

    @Test
    void urlDaImagem_DevolveAUrlAntigaComoEstaSemChamarOS3() {
        assertThat(produtoService.urlDaImagem("https://cf.shopee.com.br/file/abc.jpg"))
                .isEqualTo("https://cf.shopee.com.br/file/abc.jpg");
        verifyNoInteractions(gatewayArquivo);
    }

    @Test
    void urlDaImagem_SemImagemOuComValorInvalidoDevolveNulo() {
        assertThat(produtoService.urlDaImagem(null)).isNull();
        assertThat(produtoService.urlDaImagem("")).isNull();
        assertThat(produtoService.urlDaImagem("javascript:alert(1)")).isNull();
    }

    @Test
    void semEnderecoDasImagensALeituraDoProdutoContinuaEAConsultaDaUrlAvisa() {
        ProdutoServiceImpl semEndereco = new ProdutoServiceImpl(produtoRepository, null, gatewayArquivo,
                informacaoFiscalRepository, generoRepository, serieRepository, new EnderecoPublicoImagens(""));

        assertThat(semEndereco.urlDaImagem(CHAVE_IMAGEM)).isNull();
        assertThatThrownBy(() -> semEndereco.urlPublicaDaImagem(CHAVE_IMAGEM))
                .isInstanceOf(ArmazenamentoArquivoException.class);
    }

    @Test
    void create_RecusaImagemMenorQueOTamanhoMinimo() {
        when(gatewayArquivo.dimensoesDaImagem(CHAVE_IMAGEM)).thenReturn(Optional.of(new DimensoesImagem(300, 450)));
        Produto novo = criarProduto(null, "Produto Com Imagem Pequena", "Autor", "ACAO", 1, BigDecimal.TEN);

        assertThatThrownBy(() -> produtoService.create(novo))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("300 x 450");
        verify(produtoRepository, never()).create(any());
    }

    @Test
    void create_RecusaArquivoQueNaoEhImagem() {
        when(gatewayArquivo.dimensoesDaImagem(CHAVE_IMAGEM)).thenReturn(Optional.empty());
        Produto novo = criarProduto(null, "Produto Com Arquivo Invalido", "Autor", "ACAO", 1, BigDecimal.TEN);

        assertThatThrownBy(() -> produtoService.create(novo))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("PNG, JPEG ou WEBP");
        verify(produtoRepository, never()).create(any());
    }

    @Test
    void create_RecusaImagemQueAindaNaoFoiEnviada() {
        when(gatewayArquivo.existe(CHAVE_IMAGEM)).thenReturn(false);
        Produto novo = criarProduto(null, "Produto Sem Upload Feito", "Autor", "ACAO", 1, BigDecimal.TEN);

        assertThatThrownBy(() -> produtoService.create(novo))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("imagem");
        verify(produtoRepository, never()).create(any());
    }

    @Test
    void create_RecusaUrlNoLugarDaChaveDaImagem() {
        Produto novo = criarProduto(null, "Produto Com Url Inteira", "Autor", "ACAO", 1, BigDecimal.TEN);
        novo.setEnderecoImagem("https://bucket.s3.amazonaws.com/produtos/x/imagem.png?X-Amz-Signature=abc");

        assertThatThrownBy(() -> produtoService.create(novo)).isInstanceOf(RegraDeNegocioException.class);
        verify(produtoRepository, never()).create(any());
    }

    @Test
    void update_MantendoAImagemAntigaNaoExigeNovoEnvio() {
        Produto atual = criarProduto(1L, "Legado", "Autor", "ACAO", 1, BigDecimal.TEN);
        atual.setEnderecoImagem("https://cf.shopee.com.br/file/abc.jpg");
        Produto editado = criarProduto(1L, "Legado Editado", "Autor", "ACAO", 2, BigDecimal.TEN);
        editado.setEnderecoImagem("https://cf.shopee.com.br/file/abc.jpg");
        when(produtoRepository.findById(1L)).thenReturn(atual);
        when(produtoRepository.update(editado)).thenReturn(editado);

        assertThat(produtoService.update(editado).getNome()).isEqualTo("Legado Editado");
        verify(gatewayArquivo, never()).existe(any());
        verify(gatewayArquivo, never()).dimensoesDaImagem(any());
    }

    @Test
    void update_TrocandoAImagemExigeQueANovaTenhaSidoEnviada() {
        Produto atual = criarProduto(1L, "Produto Com Imagem Nova", "Autor", "ACAO", 1, BigDecimal.TEN);
        atual.setEnderecoImagem("https://cf.shopee.com.br/file/abc.jpg");
        Produto editado = criarProduto(1L, "Produto Com Imagem Nova", "Autor", "ACAO", 1, BigDecimal.TEN);
        when(produtoRepository.findById(1L)).thenReturn(atual);
        when(gatewayArquivo.existe(CHAVE_IMAGEM)).thenReturn(false);

        assertThatThrownBy(() -> produtoService.update(editado)).isInstanceOf(RegraDeNegocioException.class);
        verify(produtoRepository, never()).update(any());
    }

    @Test
    void reativar_ReativaEGravaOProduto() {
        // Arrange
        Produto produto = criarProduto(1L, "Produto Para Reativar", "Autor", "ACAO", 3, BigDecimal.TEN);
        produto.desativar();
        when(produtoRepository.findById(1L)).thenReturn(produto);
        when(produtoRepository.update(any(Produto.class))).thenAnswer(inv -> inv.getArgument(0));

        // Act
        produtoService.reativar(1L);

        // Assert
        ArgumentCaptor<Produto> gravado = ArgumentCaptor.forClass(Produto.class);
        verify(produtoRepository).update(gravado.capture());
        assertThat(gravado.getValue().isAtivo()).isTrue();
    }

    @Test
    void reativar_ProdutoInexistenteResponde404() {
        when(produtoRepository.findById(999L)).thenThrow(new NoSuchElementException());

        assertThatThrownBy(() -> produtoService.reativar(999L)).isInstanceOf(ResourceNotFoundException.class);
        verify(produtoRepository, never()).update(any());
    }

    @Test
    void listarDesativados_TrazAPaginaDeDesativadosDoRepositorio() {
        Produto desativado = criarProduto(5L, "Produto Desativado Listado", "Autor", "ACAO", 1, BigDecimal.TEN);
        desativado.desativar();
        Page<Produto> pagina = new Page<>(1, 0, List.of(desativado));
        when(produtoRepository.pesquisarDesativados(FiltroProduto.vazio(), new Paginacao(0, 10))).thenReturn(pagina);

        assertThat(produtoService.listarDesativados(FiltroProduto.vazio(), 0, 10).pagina().pageItems()).containsExactly(desativado);
    }

    // ---- Perfil fiscal ----

    @Test
    void create_ExigePerfilFiscal() {
        Produto novo = criarProduto(null, "Produto Sem Perfil Fiscal", "Autor", "ACAO", 1, BigDecimal.TEN);
        novo.setInformacaoFiscal(null);

        assertThatThrownBy(() -> produtoService.create(novo))
                .isInstanceOf(ValidacaoException.class)
                .satisfies(e -> assertThat(((ValidacaoException) e).getErros()).containsKey("informacaoFiscal"));
        verify(produtoRepository, never()).create(any());
    }

    @Test
    void create_PerfilFiscalInexistenteResponde400() {
        Produto novo = criarProduto(null, "Produto Perfil Inexistente", "Autor", "ACAO", 1, BigDecimal.TEN);
        novo.setInformacaoFiscal(new InformacaoFiscal(999L, null, null, null, null, null, null, null, null, null, null, null));
        when(informacaoFiscalRepository.findById(999L)).thenThrow(new NoSuchElementException());

        assertThatThrownBy(() -> produtoService.create(novo))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("perfil fiscal");
        verify(produtoRepository, never()).create(any());
    }

    @Test
    void create_GravaComOPerfilFiscalCompletoDoCadastro() {
        Produto novo = criarProduto(null, "Produto Com Perfil Fiscal", "Autor", "ACAO", 1, BigDecimal.TEN);
        novo.setInformacaoFiscal(new InformacaoFiscal(1L, null, null, null, null, null, null, null, null, null, null, null));
        when(produtoRepository.create(any(Produto.class))).thenAnswer(inv -> inv.getArgument(0));

        Produto criado = produtoService.create(novo);

        assertThat(criado.getInformacaoFiscal().getNome()).isEqualTo("Padrão Shopee");
        assertThat(criado.getInformacaoFiscal().getCsosn().codigo()).isEqualTo("102");
    }

    // ---- Pesquisa ----

    private static FiltroProduto filtroDe(String busca, String genero, String min, String max) {
        return new FiltroProduto(busca, null, genero, min == null ? null : new BigDecimal(min),
                max == null ? null : new BigDecimal(max), null, null);
    }

    @Test
    void pesquisar_RepassaOFiltroEAPaginaAoRepositorio() {
        FiltroProduto filtro = filtroDe("one piece", "AVENTURA", "10", "50");
        Page<Produto> pagina = new Page<>(1, 0, List.of());
        when(produtoRepository.pesquisar(filtro, new Paginacao(2, 100))).thenReturn(pagina);

        assertThat(produtoService.pesquisar(filtro, 2, 500)).isEqualTo(ResultadoPesquisa.de(pagina));
    }

    @Test
    void pesquisar_ComFiltroInvalidoInformaOCampoENaoConsulta() {
        assertThatThrownBy(() -> produtoService.pesquisar(filtroDe("a", null, "80", "20"), 0, 10))
                .isInstanceOfSatisfying(ValidacaoException.class, e -> assertThat(e.getErros())
                        .containsEntry("busca", "A busca deve ter entre 2 e 100 caracteres")
                        .containsEntry("faixaDePreco", "O preço mínimo não pode ser maior que o preço máximo"));
        verify(produtoRepository, never()).pesquisar(any(), any());
    }

    @Test
    void pesquisar_ComGeneroQueNaoExisteERecusada() {
        assertThatThrownBy(() -> produtoService.pesquisar(filtroDe(null, "CULINARIA", null, null), 0, 10))
                .isInstanceOf(RegraDeNegocioException.class).hasMessageContaining("gênero");
        verify(produtoRepository, never()).pesquisar(any(), any());
    }

    private static final Page<Produto> VAZIA = new Page<>(0, 0, List.of(), 0L);

    @Test
    void pesquisar_SemResultadoTentaGrafiaParecidaEAvisa() {
        FiltroProduto filtro = filtroDe("narto", null, null, null);
        Page<Produto> parecidos = new Page<>(1, 0, List.of(criarProduto(1L, "Naruto Volume 1", "Kishimoto", "ACAO", 1, BigDecimal.TEN)), 1L);
        when(produtoRepository.pesquisar(filtro, new Paginacao(0, 10))).thenReturn(VAZIA);
        when(produtoRepository.pesquisarParecidos(filtro, true, new Paginacao(0, 10))).thenReturn(parecidos);

        assertThat(produtoService.pesquisar(filtro, 0, 10)).isEqualTo(new ResultadoPesquisa<>(parecidos, true));
    }

    @Test
    void pesquisar_SemParecidosDevolveVazioSemAviso() {
        FiltroProduto filtro = filtroDe("xyzabc", null, null, null);
        when(produtoRepository.pesquisar(filtro, new Paginacao(0, 10))).thenReturn(VAZIA);
        when(produtoRepository.pesquisarParecidos(filtro, true, new Paginacao(0, 10))).thenReturn(VAZIA);

        assertThat(produtoService.pesquisar(filtro, 0, 10)).isEqualTo(ResultadoPesquisa.de(VAZIA));
    }

    @Test
    void pesquisar_SemTextoOuComResultadoNaoTentaParecidos() {
        FiltroProduto semTexto = filtroDe(null, "AVENTURA", null, null);
        FiltroProduto comResultado = filtroDe("naruto", null, null, null);
        when(produtoRepository.pesquisar(semTexto, new Paginacao(0, 10))).thenReturn(VAZIA);
        // Página além da última: há resultados, só não nesta página
        when(produtoRepository.pesquisar(comResultado, new Paginacao(9, 10))).thenReturn(new Page<>(1, 9, List.of(), 3L));

        produtoService.pesquisar(semTexto, 0, 10);
        produtoService.pesquisar(comResultado, 9, 10);

        verify(produtoRepository, never()).pesquisarParecidos(any(), anyBoolean(), any());
    }

    @Test
    void listarDesativados_ValidaOFiltroETambemAceitaGrafiaParecida() {
        FiltroProduto filtro = filtroDe("narto", null, null, null);
        Page<Produto> parecidos = new Page<>(1, 0, List.of(), 1L);
        when(produtoRepository.pesquisarDesativados(filtro, new Paginacao(0, 10))).thenReturn(VAZIA);
        when(produtoRepository.pesquisarParecidos(filtro, false, new Paginacao(0, 10))).thenReturn(parecidos);

        assertThat(produtoService.listarDesativados(filtro, 0, 10)).isEqualTo(new ResultadoPesquisa<>(parecidos, true));
        assertThatThrownBy(() -> produtoService.listarDesativados(filtroDe("a", null, null, null), 0, 10))
                .isInstanceOf(ValidacaoException.class);
    }

    @Test
    void sugerirAutores_PedeAte10AoRepositorioAPartirDe2Letras() {
        when(produtoRepository.sugerirAutores("od", 10)).thenReturn(List.of("Eiichiro Oda"));

        assertThat(produtoService.sugerirAutores(" od ")).containsExactly("Eiichiro Oda");
        assertThat(produtoService.sugerirAutores("o")).isEmpty();
        assertThat(produtoService.sugerirAutores(null)).isEmpty();
        assertThat(produtoService.sugerirAutores("o".repeat(101))).isEmpty();
        verify(produtoRepository, times(1)).sugerirAutores(anyString(), anyInt());
    }

    @Test
    void sugerirTitulos_SeriesVemAntesEOTotalNaoPassaDe8() {
        SugestaoPesquisa serie = SugestaoPesquisa.serie(5L, "Naruto");
        SugestaoPesquisa produto = SugestaoPesquisa.produto(1L, "Guia do Naruto");
        when(produtoRepository.sugerirSeries("na", 8)).thenReturn(List.of(serie));
        when(produtoRepository.sugerirTitulos("na", 7)).thenReturn(List.of(produto));

        assertThat(produtoService.sugerirTitulos("na")).containsExactly(serie, produto);
    }

    @Test
    void sugerirTitulos_ComOitoSeriesNaoConsultaProdutos() {
        when(produtoRepository.sugerirSeries("na", 8)).thenReturn(java.util.Collections.nCopies(8, SugestaoPesquisa.serie(5L, "Naruto")));

        assertThat(produtoService.sugerirTitulos("na")).hasSize(8);
        verify(produtoRepository, never()).sugerirTitulos(anyString(), anyInt());
    }

    @Test
    void create_UsaASerieCadastrada() {
        Produto produto = criarProduto(null, "Naruto Volume 1", "Kishimoto", "ACAO", 10, BigDecimal.TEN);
        produto.setSerie(Serie.comId(5L));
        produto.setNumeroVolume(1);
        when(produtoRepository.create(any(Produto.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThat(produtoService.create(produto).getSerie()).isEqualTo(NARUTO);
    }

    @Test
    void create_SerieInexistenteRecusada() {
        Produto produto = criarProduto(null, "Naruto Volume 1", "Kishimoto", "ACAO", 10, BigDecimal.TEN);
        produto.setSerie(Serie.comId(99L));

        assertThatThrownBy(() -> produtoService.create(produto)).isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("A série informada não existe. Escolha uma série cadastrada.");
        verify(produtoRepository, never()).create(any());
    }

    @Test
    void update_SemInformarASerieMantemAAtual() {
        Produto gravado = criarProduto(1L, "Naruto Volume 1", "Kishimoto", "ACAO", 10, BigDecimal.TEN);
        gravado.setSerie(NARUTO);
        gravado.setNumeroVolume(1);
        when(produtoRepository.findById(1L)).thenReturn(gravado);
        when(produtoRepository.update(any(Produto.class))).thenAnswer(inv -> inv.getArgument(0));

        Produto atualizado = produtoService.update(criarProduto(1L, "Naruto Volume 1", "Kishimoto", "ACAO", 5, BigDecimal.TEN));

        assertThat(atualizado.getSerie()).isEqualTo(NARUTO);
        assertThat(atualizado.getNumeroVolume()).isEqualTo(1);
    }

    @Test
    void pesquisar_SerieInexistenteRecusada() {
        FiltroProduto filtro = new FiltroProduto(null, null, null, null, null, null, false, false, null, null, 99L);

        assertThatThrownBy(() -> produtoService.pesquisar(filtro, 0, 10)).isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("A série informada não existe. Escolha uma série cadastrada.");
    }

    @Test
    void sugerirTitulos_PedeAte8AoRepositorioAPartirDe2Letras() {
        List<SugestaoPesquisa> naruto = List.of(SugestaoPesquisa.produto(1L, "Naruto Volume 1"));
        when(produtoRepository.sugerirTitulos("na", 8)).thenReturn(naruto);

        assertThat(produtoService.sugerirTitulos(" na ")).isEqualTo(naruto);
        assertThat(produtoService.sugerirTitulos("n")).isEmpty();
        assertThat(produtoService.sugerirTitulos(null)).isEmpty();
        assertThat(produtoService.sugerirTitulos("n".repeat(101))).isEmpty();
        verify(produtoRepository, times(1)).sugerirTitulos(anyString(), anyInt());
    }

    @Test
    void update_MantemQuemCadastrouOProduto() {
        Produto gravado = criarProduto(1L, "Produto Teste", "Jonas Oliveira", "ACAO", 10, BigDecimal.TEN);
        when(produtoRepository.findById(1L)).thenReturn(gravado);
        when(produtoRepository.update(any(Produto.class))).thenAnswer(inv -> inv.getArgument(0));
        Produto editado = criarProduto(1L, "Produto Editado", "Jonas Oliveira", "ACAO", 10, BigDecimal.TEN);
        editado.setFuncionario(null);

        assertThat(produtoService.update(editado).getFuncionario()).isEqualTo(gravado.getFuncionario());
    }

    // ---- Gêneros do produto ----

    @Test
    void create_GravaOsGenerosCadastradosComOPrincipal() {
        Produto produto = criarProduto(null, "Produto Teste", "Jonas Oliveira", "ACAO", 10, BigDecimal.valueOf(100));
        produto.setGeneros(List.of(Genero.valueOf("DRAMA")));
        when(produtoRepository.create(any(Produto.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThat(produtoService.create(produto).getGeneros()).extracting(Genero::id, Genero::codigo)
                .containsExactly(org.assertj.core.groups.Tuple.tuple(1L, "ACAO"), org.assertj.core.groups.Tuple.tuple(4L, "DRAMA"));
    }

    @Test
    void create_ComGeneroQueNaoExisteNaoGrava() {
        Produto produto = criarProduto(null, "Produto Teste", "Jonas Oliveira", "ACAO", 10, BigDecimal.valueOf(100));
        produto.setGeneros(List.of(Genero.valueOf("CULINARIA")));

        assertThatThrownBy(() -> produtoService.create(produto)).isInstanceOf(RegraDeNegocioException.class);
        verify(produtoRepository, never()).create(any());
    }

    @Test
    void update_SemInformarGenerosMantemOsGravados() {
        Produto gravado = criarProduto(1L, "Produto Teste", "Jonas Oliveira", "ACAO", 10, BigDecimal.valueOf(100));
        gravado.setGeneros(List.of(new Genero(1L, "ACAO", "ACAO"), new Genero(4L, "DRAMA", "DRAMA")));
        when(produtoRepository.findById(1L)).thenReturn(gravado);
        when(produtoRepository.update(any(Produto.class))).thenAnswer(inv -> inv.getArgument(0));

        Produto editado = criarProduto(1L, "Produto Editado", "Jonas Oliveira", "ACAO", 10, BigDecimal.valueOf(100));

        assertThat(produtoService.update(editado).getGeneros()).extracting(Genero::codigo).containsExactly("ACAO", "DRAMA");
    }
}
