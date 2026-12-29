package br.com.fiap.rei_dos_piratas.application.service.impl;

import br.com.fiap.rei_dos_piratas.application.service.CarrinhoService;
import br.com.fiap.rei_dos_piratas.application.service.ClienteService;
import br.com.fiap.rei_dos_piratas.application.service.PedidoService;
import br.com.fiap.rei_dos_piratas.application.service.ProdutoService;
import br.com.fiap.rei_dos_piratas.application.service.UsuarioAtualService;
import br.com.fiap.rei_dos_piratas.domain.Enum.TipoPagamentoEnum;
import br.com.fiap.rei_dos_piratas.domain.entity.*;
import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import br.com.fiap.rei_dos_piratas.domain.gateway.ExecutorTransacional;
import br.com.fiap.rei_dos_piratas.domain.repository.CarrinhoRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Slf4j
public class CarrinhoServiceImpl implements CarrinhoService {

    private final CarrinhoRepository repository;

    private final PedidoService pedidoService;

    private final ProdutoService produtoService;

    private final ClienteService clienteService;

    private final UsuarioAtualService usuarioAtual;

    private final ExecutorTransacional executorTransacional;

    public CarrinhoServiceImpl(CarrinhoRepository repository, PedidoService pedidoService, ProdutoService produtoService, ClienteService clienteService, UsuarioAtualService usuarioAtual, ExecutorTransacional executorTransacional) {
        this.executorTransacional = executorTransacional;
        this.usuarioAtual = usuarioAtual;
        this.repository = repository;
        this.pedidoService = pedidoService;
        this.produtoService = produtoService;
        this.clienteService = clienteService;
    }

    @Transactional
    @Override
    public Carrinho adicionarProduto(ItemProdutoPedido itemProdutoPedido) {
        Produto produto = produtoService.findById(itemProdutoPedido.getProduto().getId());
        produto.exigirDisponivel();

        IdentidadeConta usuario = this.usuarioAtual.identidade();
        Cliente cliente = clienteService.findById(usuario.id());

        log.info("[CARRINHO] Cliente ID={} adicionando produto ID={} - quantidade: {}",
                cliente.getId(), produto.getId(), itemProdutoPedido.getQuantidade());

        Carrinho carrinho = cliente.getCarrinho();
        // Soma na mesma linha; a quantidade final (já no carrinho + nova) não passa do estoque
        carrinho.adicionar(produto, itemProdutoPedido.getQuantidade());

        Carrinho carrinhoAtualizado = this.repository.update(carrinho);
        log.info("[CARRINHO] Carrinho do cliente ID={} atualizado com sucesso - total de itens: {}",
                cliente.getId(), carrinhoAtualizado.getProdutosAdicionados().size());
        return carrinhoAtualizado;
    }

    @Transactional
    @Override
    public Carrinho removerProduto(ItemProdutoPedido itemProdutoPedido) {
        Produto produto = produtoService.findById(itemProdutoPedido.getProduto().getId());

        IdentidadeConta usuario = this.usuarioAtual.identidade();
        Cliente cliente = clienteService.findById(usuario.id());

        log.info("[CARRINHO] Cliente ID={} removendo produto ID={} ('{}') - quantidade: {}",
                cliente.getId(), produto.getId(), produto.getNome(), itemProdutoPedido.getQuantidade());

        Carrinho carrinho = cliente.getCarrinho();

        // 1. Corrigido o filtro: agora ele olha para o 'item' da lista
        Optional<ItemProdutoCarrinho> produtoRemovido = carrinho
                .getProdutosAdicionados()
                .stream()
                .filter(item -> item.getProduto().getId().equals(produto.getId()))
                .findFirst();

        if (produtoRemovido.isEmpty()) {
            log.warn("[CARRINHO] Tentativa de remover produto ID={} que não está no carrinho do cliente ID={}",
                    produto.getId(), cliente.getId());
            throw new RegraDeNegocioException("Esse produto não foi incluído no carrinho.");
        }

        ItemProdutoCarrinho itemAtual = produtoRemovido.get();

        // 2. Calculamos a nova quantidade
        int novaQuantidade = itemAtual.getQuantidade() - itemProdutoPedido.getQuantidade();

        // 3. Corrigida a lógica matemática: se zerar ou ficar negativo, remove da lista
        if (novaQuantidade <= 0) {
            log.debug("[CARRINHO] Quantidade resultante <= 0 - removendo produto ID={} completamente do carrinho", produto.getId());
            carrinho.getProdutosAdicionados().remove(itemAtual);
        } else {
            log.debug("[CARRINHO] Atualizando quantidade do produto ID={} de {} para {}",
                    produto.getId(), itemAtual.getQuantidade(), novaQuantidade);
            itemAtual.setQuantidade(novaQuantidade);
            itemAtual.setPrecoUnitario(produto.getPreco());
        }

        Carrinho carrinhoAtualizado = this.repository.update(carrinho);
        log.info("[CARRINHO] Produto removido com sucesso - carrinho do cliente ID={} com {} item(ns) restante(s)",
                cliente.getId(), carrinhoAtualizado.getProdutosAdicionados().size());
        return carrinhoAtualizado;
    }

    @Transactional
    @Override
    public Carrinho limparCarrinho() {
        IdentidadeConta usuario = this.usuarioAtual.identidade();
        Cliente cliente = clienteService.findById(usuario.id());

        log.info("[CARRINHO] Limpando carrinho do cliente ID={}", cliente.getId());

        Carrinho carrinho = cliente.getCarrinho();
        carrinho.setProdutosAdicionados(new ArrayList<>());

        Carrinho carrinhoLimpo = this.repository.update(carrinho);
        log.info("[CARRINHO] Carrinho do cliente ID={} limpo com sucesso", cliente.getId());
        return carrinhoLimpo;
    }

    @Override
    @Transactional(readOnly = true)
    public Carrinho visualizarCarrinho() {
        IdentidadeConta usuario = this.usuarioAtual.identidade();
        log.debug("[CARRINHO] Visualizando carrinho do cliente ID={}", usuario.id());
        return this.clienteService.findById(usuario.id()).getCarrinho();
    }

    @Transactional
    @Override
    public Carrinho alterarQuantidade(Long produtoId, int quantidade) {
        Produto produto = produtoService.findById(produtoId);
        IdentidadeConta usuario = this.usuarioAtual.identidade();
        Cliente cliente = clienteService.findById(usuario.id());

        log.info("[CARRINHO] Cliente ID={} alterando a quantidade do produto ID={} para {}",
                cliente.getId(), produtoId, quantidade);

        Carrinho carrinho = cliente.getCarrinho();
        carrinho.definirQuantidade(produto, quantidade);

        Carrinho carrinhoAtualizado = this.repository.update(carrinho);
        log.info("[CARRINHO] Quantidade alterada - carrinho do cliente ID={} com {} item(ns)",
                cliente.getId(), carrinhoAtualizado.getProdutosAdicionados().size());
        return carrinhoAtualizado;
    }

    @Override
    public Pedido finalizarCompra(Endereco enderecoEntrega, Long freteServiceId, TipoPagamentoEnum tipoPagamento) {
        return finalizarCompra(enderecoEntrega, freteServiceId, tipoPagamento, null);
    }

    /**
     * Não é {@code @Transactional}: o {@link PedidoService#fazerPedido(Pedido)} fala com o fornecedor de pagamento
     * entre transações próprias, e uma transação aberta aqui envolveria todas elas.
     */
    @Override
    public Pedido finalizarCompra(Endereco enderecoEntrega, Long freteServiceId, TipoPagamentoEnum tipoPagamento,
                                  String codigoCupom) {
        Pedido pedido = this.executorTransacional.emTransacao(
                () -> this.montarPedido(enderecoEntrega, freteServiceId, tipoPagamento, codigoCupom));
        Pedido pedidoFinalizado = this.pedidoService.fazerPedido(pedido);

        log.info("[CARRINHO] Compra finalizada com sucesso - pedido ID={} criado para cliente ID={}",
                pedidoFinalizado.getId(), pedido.getCliente().getId());

        try {
            this.executorTransacional.emTransacao(this::limparCarrinho);
        } catch (RuntimeException e) {
            // O pedido já foi feito: um erro aqui levaria o cliente a comprar de novo
            log.error("[CARRINHO] Pedido ID={} feito, mas o carrinho não foi limpo: {}",
                    pedidoFinalizado.getId(), e.getClass().getSimpleName());
        }

        return pedidoFinalizado;
    }

    /** O carrinho é LAZY: precisa da transação. */
    private Pedido montarPedido(Endereco enderecoEntrega, Long freteServiceId, TipoPagamentoEnum tipoPagamento,
                                String codigoCupom) {

        IdentidadeConta usuario = this.usuarioAtual.identidade();
        Cliente cliente = clienteService.findById(usuario.id());

        log.info("[CARRINHO] Cliente ID={} iniciando finalização de compra - CEP entrega: {}, serviço frete ID: {}",
                cliente.getId(), enderecoEntrega.getCep(), freteServiceId);

        Carrinho carrinho = cliente.getCarrinho();

        if (carrinho.getProdutosAdicionados().isEmpty()) {
            log.warn("[CARRINHO] Cliente ID={} tentou finalizar compra com carrinho vazio", cliente.getId());
            throw new RegraDeNegocioException("O carrinho está vazio! Adicione itens para finalizar a compra!");
        }

        log.debug("[CARRINHO] Carrinho do cliente ID={} possui {} item(ns) - convertendo para pedido",
                cliente.getId(), carrinho.getProdutosAdicionados().size());

        List<ItemProdutoPedido> produtosAdicionados = carrinho
                .getProdutosAdicionados()
                .stream()
                .map(ItemProdutoCarrinho::paraItemPedido)
                .collect(Collectors.toList());

        Pedido pedido = new Pedido(cliente, enderecoEntrega, produtosAdicionados, freteServiceId, tipoPagamento);
        // Cupom opcional: o PedidoService confere e aplica (código em branco = sem cupom)
        pedido.setCodigoCupom(codigoCupom);
        return pedido;
    }
}
