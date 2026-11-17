package br.com.fiap.rei_dos_piratas.interfaces.controller.impl;

import br.com.fiap.rei_dos_piratas.application.service.FuncionarioService;
import br.com.fiap.rei_dos_piratas.application.service.ProdutoService;
import br.com.fiap.rei_dos_piratas.domain.Enum.CategoriaEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.CondicaoEnum;
import br.com.fiap.rei_dos_piratas.domain.entity.Funcionario;
import br.com.fiap.rei_dos_piratas.domain.entity.Page;
import br.com.fiap.rei_dos_piratas.domain.entity.Perfil;
import br.com.fiap.rei_dos_piratas.domain.entity.Produto;
import br.com.fiap.rei_dos_piratas.interfaces.controller.ProdutoController;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.ProdutoInDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.ProdutoOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.UrlPreassinadaOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.UploadImagemProdutoOutDto;
import br.com.fiap.rei_dos_piratas.application.service.UrlUploadGerada;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ProdutoControllerImplTest {

    private ProdutoService produtoService;
    private FuncionarioService funcionarioService;
    private ProdutoController produtoController;

    @BeforeEach
    void setUp() {
        this.produtoService = mock(ProdutoService.class);
        this.funcionarioService = mock(FuncionarioService.class);
        this.produtoController = new ProdutoControllerImpl(produtoService, funcionarioService);
    }

    private Funcionario criarFuncionario() {
        Perfil perfilFuncionario = new Perfil(1L, "FUNCIONARIO", "Perfil de funcionário", null);
        return new Funcionario(
                "vendedor01",
                1L,
                "Joao Vendedor",
                "joao@gmail.com",
                "senha123",
                true,
                LocalDate.now(),
                perfilFuncionario,
                null,
                BigDecimal.valueOf(1000));
    }

    private Produto criarProduto(Long id) {
        return new Produto(
                id,
                "Action Figure One Piece Luffy Gear 5",
                "Action figure do Luffy em alta qualidade com detalhes incriveis",
                "Eiichiro Oda",
                CategoriaEnum.AVENTURA,
                "http://imagem.com/luffy.jpg",
                BigDecimal.valueOf(100),
                BigDecimal.valueOf(120),
                3,
                BigDecimal.valueOf(20),
                BigDecimal.valueOf(15),
                BigDecimal.valueOf(2),
                BigDecimal.valueOf(3),
                CondicaoEnum.NOVO,
                criarFuncionario());
    }

    @Test
    void findById() {
        Produto produto = criarProduto(1L);
        when(produtoService.findById(1L)).thenReturn(produto);

        ProdutoOutDto dto = produtoController.findById(1L);

        verify(produtoService, times(1)).findById(1L);
        assertThat(dto.id()).isEqualTo(1L);
        assertThat(dto.autor()).isEqualTo("Eiichiro Oda");
        assertThat(dto.categoria()).isEqualTo(CategoriaEnum.AVENTURA);
    }

    @Test
    void gerarUrlPreAssinadaUpload_DeveRetornarKeyEUrlGeradasPeloServico() {
        when(produtoService.gerarUrlPreAssinadaUpload("image/png"))
                .thenReturn(new UrlUploadGerada("produtos/capas/capa.png", "https://exemplo.com/capa.png?assinatura=temporaria"));

        UploadImagemProdutoOutDto resultado = produtoController.gerarUrlPreAssinadaUpload("image/png");

        assertThat(resultado.key()).isEqualTo("produtos/capas/capa.png");
        assertThat(resultado.url()).isEqualTo("https://exemplo.com/capa.png?assinatura=temporaria");
    }

    @Test
    void findById_PreencheAUrlDeExibicaoDaImagem() {
        Produto produto = criarProduto(1L);
        when(produtoService.findById(1L)).thenReturn(produto);
        when(produtoService.urlDaImagem(produto.getEnderecoImagem())).thenReturn("https://exemplo.com/img?assinatura=1");

        ProdutoOutDto dto = produtoController.findById(1L);

        assertThat(dto.urlImagem()).isEqualTo("https://exemplo.com/img?assinatura=1");
        assertThat(dto.enderecoImagem()).isEqualTo(produto.getEnderecoImagem());
    }

    @Test
    void findById_InformaQueOProdutoEstaDesativado() {
        Produto produto = criarProduto(1L);
        produto.desativar();
        when(produtoService.findById(1L)).thenReturn(produto);

        assertThat(produtoController.findById(1L).ativo()).isFalse();
    }

    @Test
    void findAll_PreencheAUrlDeExibicaoDeCadaProduto() {
        when(produtoService.findAll(0, 10)).thenReturn(new Page<>(1, 0, List.of(criarProduto(1L), criarProduto(2L))));
        when(produtoService.urlDaImagem(any())).thenReturn("https://exemplo.com/img?assinatura=2");

        Page<ProdutoOutDto> resultado = produtoController.findAll(0, 10);

        assertThat(resultado.pageItems()).allSatisfy(p -> assertThat(p.urlImagem()).isEqualTo("https://exemplo.com/img?assinatura=2"));
    }

    @Test
    void findAll() {
        Page<Produto> page = new Page<>(1, 0, List.of(criarProduto(1L), criarProduto(2L)));
        when(produtoService.findAll(0, 10)).thenReturn(page);

        Page<ProdutoOutDto> result = produtoController.findAll(0, 10);

        verify(produtoService, times(1)).findAll(0, 10);
        assertThat(result.pageItems()).hasSize(2);
        assertThat(result.pageItems().get(0).id()).isEqualTo(1L);
    }

    @Test
    void create() {
        ProdutoInDto dtoIn = new ProdutoInDto(
                null,
                "Action Figure One Piece Luffy Gear 5",
                "Action figure do Luffy em alta qualidade com detalhes incriveis",
                "Eiichiro Oda",
                CategoriaEnum.AVENTURA,
                "http://imagem.com/luffy.jpg",
                BigDecimal.valueOf(100),
                BigDecimal.valueOf(120),
                3,
                BigDecimal.valueOf(20),
                BigDecimal.valueOf(15),
                BigDecimal.valueOf(2),
                BigDecimal.valueOf(3),
                CondicaoEnum.NOVO,
                1L);

        Funcionario funcionario = criarFuncionario();
        Produto produtoCriado = criarProduto(1L);

        when(funcionarioService.findById(1L)).thenReturn(funcionario);
        when(produtoService.create(any(Produto.class))).thenReturn(produtoCriado);

        ProdutoOutDto result = produtoController.create(dtoIn);

        verify(funcionarioService, times(1)).findById(1L);
        verify(produtoService, times(1)).create(any(Produto.class));
        assertThat(result.id()).isEqualTo(1L);
    }

    @Test
    void update() {
        Produto produtoNovo = criarProduto(1L);
        when(produtoService.update(any(Produto.class))).thenReturn(produtoNovo);

        ProdutoOutDto result = produtoController.update(produtoNovo);

        verify(produtoService, times(1)).update(any(Produto.class));
        assertThat(result.nome()).contains("Luffy Gear 5");
    }

    @Test
    void delete() {
        produtoController.delete(1L);
        verify(produtoService, times(1)).delete(1L);
    }

    @Test
    void reativar_DelegaAoServico() {
        produtoController.reativar(3L);

        verify(produtoService).reativar(3L);
    }

    @Test
    void listarDesativados_ConverteComAUrlDaImagem() {
        Produto desativado = criarProduto(4L);
        desativado.desativar();
        when(produtoService.listarDesativados(0, 10)).thenReturn(new Page<>(1, 0, List.of(desativado)));
        when(produtoService.urlDaImagem(any())).thenReturn("https://exemplo.com/img?assinatura=3");

        Page<ProdutoOutDto> resultado = produtoController.listarDesativados(0, 10);

        assertThat(resultado.pageItems()).singleElement().satisfies(p -> {
            assertThat(p.id()).isEqualTo(4L);
            assertThat(p.ativo()).isFalse();
            assertThat(p.urlImagem()).isEqualTo("https://exemplo.com/img?assinatura=3");
        });
    }

    @Test
    void findById_InformaOPerfilFiscalDoProduto() {
        Produto produto = criarProduto(1L);
        produto.setInformacaoFiscal(new br.com.fiap.rei_dos_piratas.domain.entity.fiscal.InformacaoFiscal(
                3L, "Padrão Shopee", null, null, null, null, null, null, null, null, null, null));
        when(produtoService.findById(1L)).thenReturn(produto);

        ProdutoOutDto dto = produtoController.findById(1L);

        assertThat(dto.informacaoFiscalId()).isEqualTo(3L);
        assertThat(dto.informacaoFiscalNome()).isEqualTo("Padrão Shopee");
    }
}
