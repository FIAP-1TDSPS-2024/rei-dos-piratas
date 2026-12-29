package br.com.fiap.rei_dos_piratas.application.service.impl;

import br.com.fiap.rei_dos_piratas.application.service.UsuarioAtualService;
import br.com.fiap.rei_dos_piratas.domain.Enum.TipoConta;
import br.com.fiap.rei_dos_piratas.domain.entity.*;
import br.com.fiap.rei_dos_piratas.domain.exceptions.EstoqueDesatualizadoException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.EstoqueInsuficienteException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.ResourceNotFoundException;
import br.com.fiap.rei_dos_piratas.domain.repository.MovimentacaoEstoqueRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.ProdutoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class EstoqueServiceImplTest {
    private static final Instant AGORA = Instant.parse("2026-12-29T17:32:00Z");

    private final ProdutoRepository produtos = mock(ProdutoRepository.class);
    private final MovimentacaoEstoqueRepository movimentacoes = mock(MovimentacaoEstoqueRepository.class);
    private final UsuarioAtualService usuarioAtual = mock(UsuarioAtualService.class);
    private final EstoqueServiceImpl service =
            new EstoqueServiceImpl(produtos, movimentacoes, usuarioAtual,
                    jakarta.validation.Validation.buildDefaultValidatorFactory().getValidator(), Clock.fixed(AGORA, ZoneOffset.UTC));

    @BeforeEach
    void funcionarioLogado() {
        logado(TipoConta.FUNCIONARIO);
    }

    private void logado(TipoConta tipo) {
        when(usuarioAtual.identidade()).thenReturn(new IdentidadeConta(tipo, 7L));
        when(usuarioAtual.identidadeSeAutenticado()).thenReturn(Optional.of(new IdentidadeConta(tipo, 7L)));
    }

    // ---- Ajuste (+ e −) ----

    @Test
    void ajustarGravaADiferencaERegistraQuemFez() {
        when(produtos.ajustarEstoque(1L, 3)).thenReturn(true);
        when(produtos.estoqueAtual(1L)).thenReturn(13);

        assertThat(service.ajustar(1L, 3)).isEqualTo(new AjusteEstoque(1L, 10, 13, null, AGORA));

        verify(movimentacoes).registrar(MovimentacaoEstoque.ajusteManual(1L, 3, 13, 7L, AGORA));
    }

    @Test
    void ajusteQueDeixariaNegativoERecusadoComOEstoqueAtualESemHistorico() {
        when(produtos.estoqueAtual(1L)).thenReturn(2);

        assertThatThrownBy(() -> service.ajustar(1L, -3))
                .isInstanceOf(EstoqueInsuficienteException.class).hasMessageContaining("2");
        verifyNoInteractions(movimentacoes);
    }

    @Test
    void ajusteZeroOuForaDoLimiteERecusadoSemMexerNoBanco() {
        for (int ajuste : new int[]{0, 1_000_000, -1_000_000, Integer.MIN_VALUE}) {
            assertThatThrownBy(() -> service.ajustar(1L, ajuste)).isInstanceOf(RegraDeNegocioException.class);
        }
        verifyNoInteractions(produtos, movimentacoes);
    }

    @Test
    void produtoInexistenteViraRecursoNaoEncontrado() {
        when(produtos.estoqueAtual(99L)).thenThrow(new NoSuchElementException());

        assertThatThrownBy(() -> service.ajustar(99L, 1)).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.definir(99L, 1, 0)).isInstanceOf(ResourceNotFoundException.class);
        verifyNoInteractions(movimentacoes);
    }

    @Test
    void soFuncionarioMudaOEstoque() {
        // ids de cliente e de funcionário podem coincidir: vale o tipo da conta
        logado(TipoConta.CLIENTE);

        assertThatThrownBy(() -> service.ajustar(1L, 1)).isInstanceOf(RegraDeNegocioException.class);
        assertThatThrownBy(() -> service.definir(1L, 2, 1)).isInstanceOf(RegraDeNegocioException.class);
        verifyNoInteractions(produtos, movimentacoes);
    }

    // ---- Valor digitado ----

    @Test
    void definirGravaOValorQuandoOEstoqueAindaEOQueAPessoaViu() {
        when(produtos.definirEstoque(1L, 25, 10)).thenReturn(true);

        assertThat(service.definir(1L, 25, 10)).isEqualTo(new AjusteEstoque(1L, 10, 25, null, AGORA));

        verify(movimentacoes).registrar(MovimentacaoEstoque.ajusteManual(1L, 15, 25, 7L, AGORA));
    }

    @Test
    void definirComEstoqueJaMudadoNaoGravaEInformaOValorAtual() {
        when(produtos.estoqueAtual(1L)).thenReturn(8);

        assertThatThrownBy(() -> service.definir(1L, 25, 10))
                .isInstanceOfSatisfying(EstoqueDesatualizadoException.class, e -> assertThat(e.getEstoqueAtual()).isEqualTo(8))
                .hasMessageContaining("8");
        verifyNoInteractions(movimentacoes);
    }

    @Test
    void definirOMesmoValorNaoGravaNemEntraNoHistorico() {
        when(produtos.estoqueAtual(1L)).thenReturn(10);

        assertThat(service.definir(1L, 10, 10)).isEqualTo(new AjusteEstoque(1L, 10, 10, null, null));

        verify(produtos, never()).definirEstoque(any(), anyInt(), anyInt());
        verifyNoInteractions(movimentacoes);
    }

    @Test
    void valorNegativoOuAcimaDoLimiteERecusado() {
        assertThatThrownBy(() -> service.definir(1L, -1, 10)).isInstanceOf(RegraDeNegocioException.class);
        assertThatThrownBy(() -> service.definir(1L, 1_000_000, 10)).isInstanceOf(RegraDeNegocioException.class);
        verifyNoInteractions(produtos, movimentacoes);
    }

    // ---- Tela de estoque ----

    private static FiltroEstoque filtro(String busca) {
        return new FiltroEstoque(new FiltroProduto(busca, null, null, null, null, null, false, false, null, null),
                false, false, null, null);
    }

    @Test
    void pesquisaJuntaCadaProdutoComOUltimoAjusteEMantemAPaginacao() {
        AjusteEstoque ajuste = new AjusteEstoque(2L, 1, 4, "Ana", AGORA);
        when(produtos.pesquisarEstoque(filtro("piece"), new Paginacao(1, 50)))
                .thenReturn(new Page<>(3, 1, List.of(produto(1, 0), produto(2, 4)), 102L));
        when(movimentacoes.ultimosAjustes(List.of(1L, 2L))).thenReturn(List.of(ajuste));

        Page<ProdutoEmEstoque> pagina = service.pesquisar(filtro("piece"), 1, 50);

        assertThat(pagina.pageItems()).extracting(ProdutoEmEstoque::ultimoAjuste).containsExactly(null, ajuste);
        assertThat(pagina.totalItems()).isEqualTo(102L);
        assertThat(pagina.numberOfPages()).isEqualTo(3);
    }

    @Test
    void filtroInvalidoERecusadoSemConsultar() {
        assertThatThrownBy(() -> service.pesquisar(filtro("x"), 0, 50))
                .isInstanceOf(br.com.fiap.rei_dos_piratas.domain.exceptions.ValidacaoException.class);
        verifyNoInteractions(produtos);
    }

    @Test
    void consultaDevolveOEstoqueGravado() {
        when(produtos.estoqueAtual(1L)).thenReturn(6);
        assertThat(service.consultar(1L)).isEqualTo(6);
    }

    // ---- Pedido ----

    private static Produto produto(long id, int estoque) {
        Produto produto = new Produto();
        produto.setId(id);
        produto.setNome("Produto " + id);
        produto.setPreco(BigDecimal.TEN);
        produto.setEstoque(estoque);
        return produto;
    }

    private static Pedido pedido(ItemProdutoPedido... itens) {
        Pedido pedido = new Pedido();
        pedido.setId(5L);
        pedido.setProdutosAdicionados(List.of(itens));
        return pedido;
    }

    @Test
    void vendaSomaAsLinhasDoMesmoProdutoEBaixaEmOrdemDeId() {
        when(produtos.ajustarEstoque(any(), anyInt())).thenReturn(true);
        when(produtos.estoqueAtual(1L)).thenReturn(5);
        when(produtos.estoqueAtual(2L)).thenReturn(9);

        service.baixarVenda(pedido(new ItemProdutoPedido(produto(2, 10), 1), new ItemProdutoPedido(produto(1, 10), 3),
                new ItemProdutoPedido(produto(1, 10), 2)));

        InOrder ordem = inOrder(produtos);
        ordem.verify(produtos).ajustarEstoque(1L, -5);
        ordem.verify(produtos).ajustarEstoque(2L, -1);
        verify(movimentacoes).registrar(MovimentacaoEstoque.venda(1L, 5, 5, 5L, AGORA));
        verify(movimentacoes).registrar(MovimentacaoEstoque.venda(2L, 1, 9, 5L, AGORA));
    }

    @Test
    void vendaSemEstoqueNaHoraDaBaixaERecusadaSemHistorico() {
        when(produtos.estoqueAtual(1L)).thenReturn(1);

        assertThatThrownBy(() -> service.baixarVenda(pedido(new ItemProdutoPedido(produto(1, 10), 2))))
                .isInstanceOf(EstoqueInsuficienteException.class).hasMessageContaining("Produto 1").hasMessageContaining("1 unidades");
        verifyNoInteractions(movimentacoes);
    }

    @Test
    void conferenciaSomaAsLinhasDoMesmoProduto() {
        assertThatThrownBy(() -> service.conferirDisponibilidade(
                pedido(new ItemProdutoPedido(produto(1, 4), 3), new ItemProdutoPedido(produto(1, 4), 2))))
                .isInstanceOf(EstoqueInsuficienteException.class);
    }

    @Test
    void cancelamentoDevolveERegistra() {
        when(produtos.ajustarEstoque(1L, 5)).thenReturn(true);
        when(produtos.estoqueAtual(1L)).thenReturn(10);

        service.devolverCancelamento(pedido(new ItemProdutoPedido(produto(1, 5), 3), new ItemProdutoPedido(produto(1, 5), 2)));

        verify(movimentacoes).registrar(MovimentacaoEstoque.cancelamento(1L, 5, 10, 5L, AGORA));
    }

    // ---- Devolução ----

    @Test
    void itensDevolvidosVoltamNaQuantidadeDevolvidaComQuemDecidiu() {
        when(produtos.ajustarEstoque(1L, 1)).thenReturn(true);
        when(produtos.estoqueAtual(1L)).thenReturn(4);
        Devolucao devolucao = new Devolucao();
        devolucao.setId(9L);
        devolucao.setItens(List.of(new ItemDevolucao(null, new ItemProdutoPedido(produto(1, 3), 2), 1)));

        service.devolverItens(devolucao);

        verify(movimentacoes).registrar(MovimentacaoEstoque.devolucao(1L, 1, 4, 9L, 7L, AGORA));
        verify(produtos).ajustarEstoque(eq(1L), eq(1));
    }
}
