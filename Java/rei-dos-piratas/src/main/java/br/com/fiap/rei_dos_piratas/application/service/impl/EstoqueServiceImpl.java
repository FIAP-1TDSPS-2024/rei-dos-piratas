package br.com.fiap.rei_dos_piratas.application.service.impl;

import br.com.fiap.rei_dos_piratas.application.service.EstoqueService;
import br.com.fiap.rei_dos_piratas.application.service.UsuarioAtualService;
import br.com.fiap.rei_dos_piratas.domain.Enum.TipoConta;
import br.com.fiap.rei_dos_piratas.domain.entity.AjusteEstoque;
import br.com.fiap.rei_dos_piratas.domain.entity.Devolucao;
import br.com.fiap.rei_dos_piratas.domain.entity.FiltroEstoque;
import br.com.fiap.rei_dos_piratas.domain.entity.IdentidadeConta;
import br.com.fiap.rei_dos_piratas.domain.entity.ItemProdutoPedido;
import br.com.fiap.rei_dos_piratas.domain.entity.MovimentacaoEstoque;
import br.com.fiap.rei_dos_piratas.domain.entity.Page;
import br.com.fiap.rei_dos_piratas.domain.entity.Paginacao;
import br.com.fiap.rei_dos_piratas.domain.entity.Pedido;
import br.com.fiap.rei_dos_piratas.domain.entity.Produto;
import br.com.fiap.rei_dos_piratas.domain.entity.ProdutoEmEstoque;
import br.com.fiap.rei_dos_piratas.domain.exceptions.EstoqueDesatualizadoException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.EstoqueInsuficienteException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.ResourceNotFoundException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.ValidacaoException;
import br.com.fiap.rei_dos_piratas.domain.repository.MovimentacaoEstoqueRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.ProdutoRepository;
import jakarta.validation.Validator;
import lombok.extern.slf4j.Slf4j;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.HashMap;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
public class EstoqueServiceImpl implements EstoqueService {
    /** Teto do ajuste manual, contra erro de digitação. */
    private static final int ESTOQUE_MAXIMO = 999_999;

    private final ProdutoRepository produtos;
    private final MovimentacaoEstoqueRepository movimentacoes;
    private final UsuarioAtualService usuarioAtual;
    private final Validator validator;
    private final Clock clock;

    public EstoqueServiceImpl(ProdutoRepository produtos, MovimentacaoEstoqueRepository movimentacoes,
                              UsuarioAtualService usuarioAtual, Validator validator, Clock clock) {
        this.validator = validator;
        this.produtos = produtos;
        this.movimentacoes = movimentacoes;
        this.usuarioAtual = usuarioAtual;
        this.clock = clock;
    }

    @Override
    public void conferirDisponibilidade(Pedido pedido) {
        // Produto desativado não entra em pedido novo (inclusive o que ficou no carrinho)
        pedido.getProdutosAdicionados().forEach(item -> item.getProduto().exigirDisponivel());
        unidadesPorProduto(pedido).forEach((id, quantidade) -> {
            Produto produto = produtoDoPedido(pedido, id);
            if (produto.getEstoque() < quantidade) {
                throw estoqueInsuficiente(produto, produto.getEstoque(), quantidade);
            }
        });
    }

    @Override
    @Transactional
    public void baixarVenda(Pedido pedido) {
        unidadesPorProduto(pedido).forEach((id, unidades) -> {
            if (!this.produtos.ajustarEstoque(id, -unidades)) {
                throw estoqueInsuficiente(produtoDoPedido(pedido, id), this.produtos.estoqueAtual(id), unidades);
            }
            this.movimentacoes.registrar(MovimentacaoEstoque.venda(
                    id, unidades, this.refletirEstoque(pedido, id), pedido.getId(), this.clock.instant()));
        });
    }

    @Override
    @Transactional
    public void devolverCancelamento(Pedido pedido) {
        unidadesPorProduto(pedido).forEach((id, unidades) -> {
            this.produtos.ajustarEstoque(id, unidades);
            this.movimentacoes.registrar(MovimentacaoEstoque.cancelamento(
                    id, unidades, this.refletirEstoque(pedido, id), pedido.getId(), this.clock.instant()));
        });
    }

    @Override
    @Transactional
    public void devolverItens(Devolucao devolucao) {
        Long funcionarioId = this.usuarioAtual.identidadeSeAutenticado()
                .filter(conta -> conta.tipo() == TipoConta.FUNCIONARIO).map(IdentidadeConta::id).orElse(null);
        Map<Long, Integer> unidadesPorProduto = new TreeMap<>();
        devolucao.getItens().forEach(item -> unidadesPorProduto.merge(
                item.getItemPedido().getProduto().getId(), item.getQuantidade(), Integer::sum));
        unidadesPorProduto.forEach((id, unidades) -> {
            this.produtos.ajustarEstoque(id, unidades);
            this.movimentacoes.registrar(MovimentacaoEstoque.devolucao(id, unidades, this.produtos.estoqueAtual(id),
                    devolucao.getId(), funcionarioId, this.clock.instant()));
        });
        log.info("[ESTOQUE] Itens da devolução ID={} voltaram ao estoque ({} produto(s))", devolucao.getId(), unidadesPorProduto.size());
    }

    @Override
    @Transactional
    public AjusteEstoque ajustar(Long produtoId, int ajuste) {
        Long funcionarioId = this.funcionarioLogado();
        if (ajuste == 0 || ajuste < -ESTOQUE_MAXIMO || ajuste > ESTOQUE_MAXIMO) {
            throw new RegraDeNegocioException("Informe quantas unidades somar ou tirar (até " + ESTOQUE_MAXIMO + ").");
        }
        if (!this.produtos.ajustarEstoque(produtoId, ajuste)) {
            throw new EstoqueInsuficienteException("O estoque não pode ficar negativo: há "
                    + this.estoqueAtual(produtoId) + " unidades.");
        }
        return this.registrarAjuste(produtoId, ajuste, this.estoqueAtual(produtoId), funcionarioId);
    }

    @Override
    @Transactional
    public AjusteEstoque definir(Long produtoId, int novo, int esperado) {
        Long funcionarioId = this.funcionarioLogado();
        if (novo < 0 || novo > ESTOQUE_MAXIMO) {
            throw new RegraDeNegocioException("O estoque deve ser um número de 0 a " + ESTOQUE_MAXIMO + ".");
        }
        if (novo == esperado && this.estoqueAtual(produtoId) == esperado) {
            return new AjusteEstoque(produtoId, esperado, novo, null, null);
        }
        if (novo == esperado || !this.produtos.definirEstoque(produtoId, novo, esperado)) {
            throw new EstoqueDesatualizadoException(this.estoqueAtual(produtoId));
        }
        return this.registrarAjuste(produtoId, novo - esperado, novo, funcionarioId);
    }

    @Override
    public Page<ProdutoEmEstoque> pesquisar(FiltroEstoque filtro, int pageNumber, int pageSize) {
        Map<String, String> erros = new HashMap<>();
        this.validator.validate(filtro).forEach(erro -> erros.putIfAbsent(erro.getPropertyPath().toString(), erro.getMessage()));
        if (!erros.isEmpty()) {
            throw new ValidacaoException(erros);
        }
        Page<Produto> pagina = this.produtos.pesquisarEstoque(filtro, new Paginacao(pageNumber, pageSize));
        Map<Long, AjusteEstoque> ajustes = this.movimentacoes
                .ultimosAjustes(pagina.pageItems().stream().map(Produto::getId).toList()).stream()
                .collect(Collectors.toMap(AjusteEstoque::produtoId, Function.identity()));
        return pagina.map(produto -> new ProdutoEmEstoque(produto, ajustes.get(produto.getId())));
    }

    @Override
    public int consultar(Long produtoId) {
        return this.estoqueAtual(produtoId);
    }

    private AjusteEstoque registrarAjuste(Long produtoId, int quantidade, int resultante, Long funcionarioId) {
        MovimentacaoEstoque ajuste = MovimentacaoEstoque.ajusteManual(
                produtoId, quantidade, resultante, funcionarioId, this.clock.instant());
        this.movimentacoes.registrar(ajuste);
        log.info("[ESTOQUE] Produto ID={} ajustado em {} pelo funcionário ID={}: estoque={}",
                produtoId, quantidade, funcionarioId, resultante);
        return new AjusteEstoque(produtoId, ajuste.estoqueAnterior(), resultante, null, ajuste.data());
    }

    private Long funcionarioLogado() {
        IdentidadeConta conta = this.usuarioAtual.identidade();
        if (conta.tipo() != TipoConta.FUNCIONARIO) {
            throw new RegraDeNegocioException("Só funcionários mudam o estoque.");
        }
        return conta.id();
    }

    private int estoqueAtual(Long produtoId) {
        try {
            return this.produtos.estoqueAtual(produtoId);
        } catch (NoSuchElementException e) {
            throw new ResourceNotFoundException("Produto com ID " + produtoId + " não encontrado.");
        }
    }

    /** Soma as linhas do mesmo produto. Em ordem de id: dois pedidos com os mesmos produtos não travam um ao outro. */
    private static Map<Long, Integer> unidadesPorProduto(Pedido pedido) {
        Map<Long, Integer> unidades = new TreeMap<>();
        pedido.getProdutosAdicionados()
                .forEach(item -> unidades.merge(item.getProduto().getId(), item.getQuantidade(), Integer::sum));
        return unidades;
    }

    private static Produto produtoDoPedido(Pedido pedido, Long id) {
        return pedido.getProdutosAdicionados().stream().map(ItemProdutoPedido::getProduto)
                .filter(produto -> id.equals(produto.getId())).findFirst().orElseThrow();
    }

    /** O pedido em memória passa a mostrar o estoque gravado. */
    private int refletirEstoque(Pedido pedido, Long id) {
        int estoque = this.produtos.estoqueAtual(id);
        pedido.getProdutosAdicionados().stream().map(ItemProdutoPedido::getProduto)
                .filter(produto -> id.equals(produto.getId())).forEach(produto -> produto.setEstoque(estoque));
        return estoque;
    }

    private static EstoqueInsuficienteException estoqueInsuficiente(Produto produto, int disponivel, int pedido) {
        log.warn("[ESTOQUE] Estoque insuficiente: produto ID={}, disponível={}, pedido={}", produto.getId(), disponivel, pedido);
        return new EstoqueInsuficienteException("Estoque insuficiente! O produto " + produto.getNome() + " de ID "
                + produto.getId() + " tem apenas " + disponivel + " unidades em estoque.");
    }
}
