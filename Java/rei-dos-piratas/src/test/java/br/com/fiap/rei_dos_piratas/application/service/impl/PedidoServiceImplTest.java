package br.com.fiap.rei_dos_piratas.application.service.impl;

import br.com.fiap.rei_dos_piratas.application.service.CartaoService;
import br.com.fiap.rei_dos_piratas.application.service.EfeitosRastreio;
import br.com.fiap.rei_dos_piratas.application.service.EnderecoService;
import br.com.fiap.rei_dos_piratas.application.service.FreteService;
import br.com.fiap.rei_dos_piratas.application.service.PedidoService;
import br.com.fiap.rei_dos_piratas.application.service.UsuarioAtualService;
import br.com.fiap.rei_dos_piratas.domain.Enum.*;
import br.com.fiap.rei_dos_piratas.domain.entity.*;
import br.com.fiap.rei_dos_piratas.domain.exceptions.EstoqueInsuficienteException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.ResourceNotFoundException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.WrongStatusException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.ApiExternaException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.PagamentoRecusadoException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import br.com.fiap.rei_dos_piratas.domain.repository.DadosEmpresaRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.PedidoRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.ProdutoRepository;
import br.com.fiap.rei_dos_piratas.domain.gateway.*;
import org.mockito.ArgumentCaptor;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@org.junit.jupiter.api.extension.ExtendWith(org.springframework.boot.test.system.OutputCaptureExtension.class)
class PedidoServiceImplTest {

    private static final String URL_LOJA = "https://loja.test";

    private PedidoService pedidoService;
    private PedidoRepository pedidoRepository;
    private ProdutoRepository produtoRepository;
    /** Estoque "gravado" de cada produto criado no teste: o repositório falso soma nele, como o UPDATE do banco. */
    private final java.util.Map<Long, Integer> estoqueGravado = new java.util.HashMap<>();
    private EnderecoService enderecoService;
    private br.com.fiap.rei_dos_piratas.application.service.ClienteService clienteService;
    private FreteService freteService;
    private GatewayFrete gatewayFrete;
    private DadosEmpresaRepository dadosEmpresaRepository;
    private UsuarioAtualService usuarioAtual;
    private GatewayPagamento gatewayPagamento;
    private CartaoService cartaoService;
    private ExecutorTransacionalFalso executor;
    private br.com.fiap.rei_dos_piratas.application.service.EstornoPagamentoService estornoPagamentoService;
    private br.com.fiap.rei_dos_piratas.application.service.EmissaoNotaFiscalService emissaoNotaFiscalService;
    private br.com.fiap.rei_dos_piratas.application.service.NotaFiscalService notaFiscalService;
    private br.com.fiap.rei_dos_piratas.application.service.EmailService emailService;
    private br.com.fiap.rei_dos_piratas.application.service.CupomPedidoService cupomPedidoService;

    /** Executa na hora e registra se o trecho está dentro de uma transação. */
    static class ExecutorTransacionalFalso implements ExecutorTransacional {
        boolean dentroDeTransacao;
        int transacoes;

        @Override
        public <T> T emTransacao(java.util.function.Supplier<T> operacao) {
            transacoes++;
            dentroDeTransacao = true;
            try {
                return operacao.get();
            } finally {
                dentroDeTransacao = false;
            }
        }
    }

    @BeforeEach
    void setUp() {

        this.usuarioAtual = mock(UsuarioAtualService.class);
        autenticarComo(TipoConta.CLIENTE, 1L);

        this.pedidoRepository = mock(PedidoRepository.class);
        this.produtoRepository = mock(ProdutoRepository.class);
        when(produtoRepository.ajustarEstoque(anyLong(), anyInt())).thenAnswer(inv -> {
            int novo = estoqueGravado.get(inv.<Long>getArgument(0)) + inv.<Integer>getArgument(1);
            if (novo < 0) {
                return false;
            }
            estoqueGravado.put(inv.getArgument(0), novo);
            return true;
        });
        when(produtoRepository.estoqueAtual(anyLong())).thenAnswer(inv -> estoqueGravado.get(inv.<Long>getArgument(0)));
        this.freteService = mock(FreteService.class);
        this.gatewayFrete = mock(GatewayFrete.class);
        this.dadosEmpresaRepository = mock(DadosEmpresaRepository.class);
        this.enderecoService = mock(EnderecoService.class);
        ObjectMapper objectMapper = new ObjectMapper();
        this.clienteService = mock(br.com.fiap.rei_dos_piratas.application.service.ClienteService.class);
        when(clienteService.obterOuCriarClienteCobranca(any(), any())).thenAnswer(inv -> inv.getArgument(0));
        this.gatewayPagamento = mock(GatewayPagamento.class);
        when(gatewayPagamento.criarCobranca(any())).thenReturn(cobrancaCriada("pay_000001", new BigDecimal("219.20")));
        this.cartaoService = mock(CartaoService.class);
        this.executor = new ExecutorTransacionalFalso();
        this.estornoPagamentoService = mock(br.com.fiap.rei_dos_piratas.application.service.EstornoPagamentoService.class);
        this.emissaoNotaFiscalService = mock(br.com.fiap.rei_dos_piratas.application.service.EmissaoNotaFiscalService.class);
        this.notaFiscalService = mock(br.com.fiap.rei_dos_piratas.application.service.NotaFiscalService.class);
        this.emailService = mock(br.com.fiap.rei_dos_piratas.application.service.EmailService.class);
        this.cupomPedidoService = mock(br.com.fiap.rei_dos_piratas.application.service.CupomPedidoService.class);
        this.pedidoService = servicoComBoletoVencendoEm(3);
    }

    private PedidoService servicoComBoletoVencendoEm(int diasVencimento) {
        RegraParcelamento regraParcelamento = new RegraParcelamento(new BigDecimal("100.00"), 3);
        return new PedidoServiceImpl(pedidoRepository, new EstoqueServiceImpl(produtoRepository,
                mock(br.com.fiap.rei_dos_piratas.domain.repository.MovimentacaoEstoqueRepository.class), usuarioAtual, null, java.time.Clock.systemUTC()), enderecoService, dadosEmpresaRepository, freteService, gatewayFrete, clienteService, gatewayPagamento, usuarioAtual,
                cartaoService, regraParcelamento, new RegraBoleto(diasVencimento), executor, estornoPagamentoService,
                emissaoNotaFiscalService, notaFiscalService, emailService, cupomPedidoService, URL_LOJA);
    }

    /** Cobrança de boleto criada: id, valor líquido e URL do PDF. */
    private CobrancaCriada cobrancaDeBoleto(String id, String urlBoleto) {
        return new CobrancaCriada(id, new BigDecimal("218.20"), false, urlBoleto);
    }

    /** Cobrança criada ainda pendente (PIX/boleto ou cartão em análise de risco). */
    private CobrancaCriada cobrancaCriada(String id, BigDecimal valorLiquido) {
        return new CobrancaCriada(id, valorLiquido, false, null);
    }

    /** Cartão aprovado na própria criação da cobrança. */
    private CobrancaCriada cobrancaAprovada(String id, BigDecimal valorLiquido) {
        return new CobrancaCriada(id, valorLiquido, true, null);
    }

    private void autenticarComo(TipoConta tipo, Long id, String... permissoes) {
        IdentidadeConta identidade = new IdentidadeConta(tipo, id);
        when(usuarioAtual.identidade()).thenReturn(identidade);
        when(usuarioAtual.identidadeSeAutenticado()).thenReturn(Optional.of(identidade));
        when(usuarioAtual.possuiPermissao(anyString())).thenReturn(false);
        for (String permissao : permissoes) {
            when(usuarioAtual.possuiPermissao(permissao)).thenReturn(true);
        }
    }

    private Pedido pedidoDoCliente(Long idPedido, Cliente cliente) {
        return new Pedido(idPedido, LocalDate.now(), null, null, null, BigDecimal.valueOf(200), BigDecimal.ZERO,
                StatusEnum.AGUARDANDO_PAGAMENTO, cliente, new ArrayList<>(), criarEndereco(cliente), 1L, null, null, null, null, null, null);
    }

    private Cliente criarCliente() {
        Carrinho carrinho = new Carrinho(1L, new ArrayList<>());
        Perfil perfilCliente = new Perfil(1L, "CLIENT", "Perfil de cliente", null);

        return new Cliente(
                1L,
                "joaosilva",
                "João Silva",
                "joao@gmail.com",
                "SenhaSegura123",
                true,
                LocalDate.now(),
                perfilCliente,
                LocalDate.of(1990, 5, 15),
                SexoEnum.M,
                "52998224725",
                "11992131234",
                carrinho);
    }

    private Endereco criarEndereco(Cliente cliente) {
        Estado estado = new Estado(
                1L,
                "São Paulo",
                "SP");

        Cidade cidade = new Cidade(
                1L,
                "São Paulo",
                estado);

        return new Endereco(
                1L,
                12345,
                "12345678",
                "Avenida Paulista",
                "Bela Vista",
                true,
                cidade,
                "Brasil",
                "BR",
                cliente);
    }

    private Funcionario criarFuncionario() {
        Perfil perfilAdmin = new Perfil(1L, "ADMIN", "Perfil de administrador", null);
        return new Funcionario(
                "admin",
                1L,
                "Admin User",
                "admin@example.com",
                "senha123",
                true,
                LocalDate.now(),
                perfilAdmin,
                null,
                BigDecimal.valueOf(1000));
    }

    private List<OpcaoFrete> criarListaFretes(Long freteServiceId) {
        Transportadora company = new Transportadora(2L, "Jadlog",
                "https://sandbox.melhorenvio.com.br/images/shipping-companies/jadlog.png");
        OpcaoFrete frete = new OpcaoFrete(freteServiceId, ".Package",
                BigDecimal.valueOf(21.19), BigDecimal.valueOf(21.19), BigDecimal.ZERO, "R$", 6, company);
        return List.of(frete);
    }

    private Produto criarProduto(Long id, String nome, String autor, String categoria, int estoque, BigDecimal preco) {
        estoqueGravado.put(id, estoque);
        return new Produto(
                id,
                nome,
                "Descrição do produto " + nome,
                autor,
                CategoriaEnum.valueOf(categoria),
                "http://imagem.com/" + nome + ".jpg",
                preco,
                preco,
                estoque,
                BigDecimal.valueOf(20),
                BigDecimal.valueOf(15),
                BigDecimal.valueOf(0.2),
                BigDecimal.valueOf(0.3),
                CondicaoEnum.NOVO,
                criarFuncionario());
    }

    @Test
    void findAll_DeveRetornarPaginaDePedidos() {
        // Arrange
        Cliente cliente = criarCliente();
        Produto produto = criarProduto(1L, "Produto Teste", "Jonas Oliveira", "AVENTURA", 10, BigDecimal.valueOf(100));

        List<ItemProdutoPedido> itens = new ArrayList<>();
        itens.add(new ItemProdutoPedido(1L, produto, 2));

        Pedido pedido1 = new Pedido(1L, LocalDate.now(), null, null, null, BigDecimal.valueOf(200), BigDecimal.valueOf(0),
                StatusEnum.AGUARDANDO_PAGAMENTO, cliente, itens, criarEndereco(cliente), 1L, null, null, null, null, null, null);
        Pedido pedido2 = new Pedido(2L, LocalDate.now(), null, null, null, BigDecimal.valueOf(300), BigDecimal.valueOf(21.19),
                StatusEnum.EM_TRANSITO, cliente, itens, criarEndereco(cliente), 1L, null, null, null, null, null, null);

        List<Pedido> pedidos = List.of(pedido1, pedido2);
        Page<Pedido> page = new Page<>(1, 0, pedidos);

        // Mock do repository
        when(pedidoRepository.listAllByClient(0, 10, 1L)).thenReturn(page);

        // Act
        Page<Pedido> resultado = pedidoService.findAll(0, 10);

        // Assert
        verify(pedidoRepository, times(1)).listAllByClient(0, 10, 1L);
        assertThat(resultado.pageItems()).hasSize(2);
        assertThat(resultado.pageNumber()).isEqualTo(0);
        assertThat(resultado.numberOfPages()).isEqualTo(1);
    }

    @Test
    void findAll_FuncionarioComPermissaoDeEscritaDeveListarTodosOsPedidos() {
        autenticarComo(TipoConta.FUNCIONARIO, 5L, "PEDIDO_WRITE");
        Page<Pedido> todos = new Page<>(1, 0, List.of());
        when(pedidoRepository.listAll(0, 10)).thenReturn(todos);

        Page<Pedido> resultado = pedidoService.findAll(0, 10);

        assertThat(resultado).isSameAs(todos);
        verify(pedidoRepository, never()).listAllByClient(anyInt(), anyInt(), any());
    }

    @Test
    void findById_ClienteNaoDeveVerPedidoDeOutroCliente() {
        Cliente outroCliente = criarCliente();
        outroCliente.setId(99L);
        Pedido pedidoDeOutro = pedidoDoCliente(7L, outroCliente);
        when(pedidoRepository.findById(7L)).thenReturn(pedidoDeOutro);

        assertThatThrownBy(() -> pedidoService.findById(7L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void findById_FuncionarioDeveVerPedidoDeQualquerCliente() {
        autenticarComo(TipoConta.FUNCIONARIO, 5L);
        Cliente outroCliente = criarCliente();
        outroCliente.setId(99L);
        Pedido pedidoDeOutro = pedidoDoCliente(7L, outroCliente);
        when(pedidoRepository.findById(7L)).thenReturn(pedidoDeOutro);

        assertThat(pedidoService.findById(7L)).isSameAs(pedidoDeOutro);
    }

    @Test
    void findById_SemUsuarioAutenticadoDevePermitirAcesso_FluxosInternosEWebhooks() {
        when(usuarioAtual.identidadeSeAutenticado()).thenReturn(Optional.empty());
        Cliente outroCliente = criarCliente();
        outroCliente.setId(99L);
        Pedido pedido = pedidoDoCliente(7L, outroCliente);
        when(pedidoRepository.findById(7L)).thenReturn(pedido);

        assertThat(pedidoService.findById(7L)).isSameAs(pedido);
    }


    @Test
    void findById_DeveRetornarPedidoQuandoExistir() {
        // Arrange
        Cliente cliente = criarCliente();
        Produto produto = criarProduto(1L, "Produto Teste", "Jonas Oliveira", "ACAO", 10, BigDecimal.valueOf(100));

        List<ItemProdutoPedido> itens = new ArrayList<>();
        itens.add(new ItemProdutoPedido(1L, produto, 2));

        Pedido pedido = new Pedido(1L, LocalDate.now(), null, null, null, BigDecimal.valueOf(200), BigDecimal.valueOf(0),
                StatusEnum.AGUARDANDO_PAGAMENTO, cliente, itens, criarEndereco(cliente), 1L, null, null, null, null, null, null);

        when(pedidoRepository.findById(1L)).thenReturn(pedido);

        // Act
        Pedido resultado = pedidoService.findById(1L);

        // Assert
        verify(pedidoRepository, times(1)).findById(1L);
        assertThat(resultado).isEqualTo(pedido);
        assertThat(resultado.getId()).isEqualTo(1L);
        assertThat(resultado.getStatus()).isEqualTo(StatusEnum.AGUARDANDO_PAGAMENTO);
    }

    @Test
    void findById_DeveLancarExcecaoQuandoNaoExistir() {
        // Arrange
        when(pedidoRepository.findById(999L)).thenThrow(new NoSuchElementException());

        // Act & Assert
        assertThatThrownBy(() -> pedidoService.findById(999L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Não foi possível encontrar um pedido com o id 999");

        verify(pedidoRepository, times(1)).findById(999L);
    }

    @Test
    void fazerPedido_DeveCriarPedidoEAtualizarEstoque() {
        // Arrange
        Cliente cliente = criarCliente();
        Produto produto = criarProduto(1L, "Produto Teste", "Jonas Oliveira", "ACAO", 10, BigDecimal.valueOf(100));

        List<ItemProdutoPedido> itens = new ArrayList<>();
        itens.add(new ItemProdutoPedido(produto, 2));

        Pedido pedido = new Pedido(null, LocalDate.now(), null, null, null, BigDecimal.valueOf(200), BigDecimal.valueOf(0),
                StatusEnum.AGUARDANDO_PAGAMENTO, cliente, itens, criarEndereco(cliente), 1L, null, null, null, null, null, null);

        Pedido pedidoCriado = new Pedido(1L, LocalDate.now(), null, null, null, BigDecimal.valueOf(200), BigDecimal.valueOf(0),
                StatusEnum.AGUARDANDO_PAGAMENTO, cliente, itens, criarEndereco(cliente), 1L, null, null, null, null, null, null);
        pedido.setPagamento(Pagamento.pendente(TipoPagamentoEnum.PIX));
        pedidoCriado.setPagamento(Pagamento.pendente(TipoPagamentoEnum.PIX));

        when(pedidoRepository.create(any(Pedido.class))).thenReturn(pedidoCriado);
        when(pedidoRepository.findById(1L)).thenReturn(pedidoCriado);
        when(pedidoRepository.update(any(Pedido.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(freteService.calcularFreteProdutos(anyString(), any())).thenReturn(criarListaFretes(1L));

        // Act
        Pedido resultado = pedidoService.fazerPedido(pedido);

        // Assert
        assertThat(pedido.getValorTotal()).isEqualByComparingTo("221.19");
        produto.setPreco(new BigDecimal("150.00"));
        assertThat(itens.getFirst().getPrecoUnitario()).isEqualByComparingTo("100.00");
        verify(produtoRepository, times(1)).ajustarEstoque(any(), anyInt());
        verify(pedidoRepository, times(1)).create(pedido);
        assertThat(resultado).isNotNull();
        assertThat(resultado.getId()).isEqualTo(1L);
        assertThat(resultado.getStatus()).isEqualTo(StatusEnum.AGUARDANDO_PAGAMENTO);
        assertThat(produto.getEstoque()).isEqualTo(8); // 10 - 2
    }

    @Test
    void fazerPedido_DeveLancarExcecaoQuandoEstoqueInsuficiente() {
        // Arrange
        Cliente cliente = criarCliente();
        Produto produto = criarProduto(1L, "Produto Teste", "Jonas Oliveira", "ACAO", 4, BigDecimal.valueOf(100));

        List<ItemProdutoPedido> itens = new ArrayList<>();
        itens.add(new ItemProdutoPedido(produto, 5)); // Quantidade maior que estoque

        Pedido pedido = new Pedido(null, LocalDate.now(), null, null, null, BigDecimal.valueOf(500), BigDecimal.valueOf(0),
                StatusEnum.AGUARDANDO_PAGAMENTO, cliente, itens, criarEndereco(cliente), 1L, null, null, null, null, null, null);

        when(freteService.calcularFreteProdutos(anyString(), any())).thenReturn(criarListaFretes(1L));

        // Act & Assert
        assertThatThrownBy(() -> pedidoService.fazerPedido(pedido))
                .isInstanceOf(EstoqueInsuficienteException.class)
                .hasMessageContaining("Estoque insuficiente")
                .hasMessageContaining("Produto Teste");

        verify(produtoRepository, never()).ajustarEstoque(any(), anyInt());
        verify(pedidoRepository, never()).create(any(Pedido.class));
    }

    @Test
    void fazerPedido_DeveAtualizarEstoqueDeMultiplosProdutos() {
        // Arrange
        Cliente cliente = criarCliente();
        Produto produto1 = criarProduto(1L, "Produto Teste 1", "Jonas Oliveira", "ACAO", 10, BigDecimal.valueOf(100));
        Produto produto2 = criarProduto(2L, "Produto Teste 2", "Eichiro Oda", "AVENTURA", 10, BigDecimal.valueOf(100));

        List<ItemProdutoPedido> itens = new ArrayList<>();
        itens.add(new ItemProdutoPedido(produto1, 2));
        itens.add(new ItemProdutoPedido(produto2, 1));

        Pedido pedido = new Pedido(null, LocalDate.now(), null, null, null, BigDecimal.valueOf(350), BigDecimal.valueOf(0),
                StatusEnum.AGUARDANDO_PAGAMENTO, cliente, itens, criarEndereco(cliente), 1L, null, null, null, null, null, null);

        Pedido pedidoCriado = new Pedido(2L, LocalDate.now(), null, null, null, BigDecimal.valueOf(350), BigDecimal.valueOf(0),
                StatusEnum.AGUARDANDO_PAGAMENTO, cliente, itens, criarEndereco(cliente), 1L, null, null, null, null, null, null);
        pedido.setPagamento(Pagamento.pendente(TipoPagamentoEnum.PIX));
        pedidoCriado.setPagamento(Pagamento.pendente(TipoPagamentoEnum.PIX));

        when(pedidoRepository.create(any(Pedido.class))).thenReturn(pedidoCriado);
        when(pedidoRepository.findById(2L)).thenReturn(pedidoCriado);
        when(pedidoRepository.update(any(Pedido.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(freteService.calcularFreteProdutos(anyString(), any())).thenReturn(criarListaFretes(1L));

        // Act
        Pedido resultado = pedidoService.fazerPedido(pedido);

        // Assert
        verify(produtoRepository, times(2)).ajustarEstoque(any(), anyInt());
        verify(pedidoRepository, times(1)).create(pedido);
        assertThat(produto1.getEstoque()).isEqualTo(8);
        assertThat(produto2.getEstoque()).isEqualTo(9);
    }

    @Test
    void fazerPedido_PixDeveCriarCobrancaDoPedidoEGuardarIdEValorLiquido() {
        // Arrange
        Cliente cliente = criarCliente();
        cliente.setIdCobranca("cus_000001");
        Produto produto = criarProduto(1L, "Produto Teste", "Jonas Oliveira", "ACAO", 10, BigDecimal.valueOf(100));
        List<ItemProdutoPedido> itens = new ArrayList<>();
        itens.add(new ItemProdutoPedido(produto, 2));

        Pedido pedido = new Pedido(cliente, criarEndereco(cliente), itens, 1L, TipoPagamentoEnum.PIX);
        when(pedidoRepository.create(any(Pedido.class))).thenAnswer(invocation -> {
            Pedido salvo = invocation.getArgument(0);
            salvo.setId(10L);
            return salvo;
        });
        when(pedidoRepository.findById(10L)).thenReturn(pedido);
        when(pedidoRepository.update(any(Pedido.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(freteService.calcularFreteProdutos(anyString(), any())).thenReturn(criarListaFretes(1L));

        // Act
        Pedido resultado = pedidoService.fazerPedido(pedido);

        // Assert
        ArgumentCaptor<SolicitacaoCobranca> cobranca = ArgumentCaptor.forClass(SolicitacaoCobranca.class);
        verify(gatewayPagamento).criarCobranca(cobranca.capture());
        assertThat(cobranca.getValue().idClienteExterno()).isEqualTo("cus_000001");
        assertThat(cobranca.getValue().tipo()).isEqualTo(TipoPagamentoEnum.PIX);
        assertThat(cobranca.getValue().valor()).isEqualByComparingTo("221.19");
        assertThat(cobranca.getValue().referenciaPedido()).isEqualTo("10");
        assertThat(cobranca.getValue().tokenCartao()).isNull();
        assertThat(resultado.getPagamento().getIdCobranca()).isEqualTo("pay_000001");
        assertThat(resultado.getPagamento().getValorLiquido()).isEqualByComparingTo("219.20");
        assertThat(resultado.getPagamento().getValor()).isEqualByComparingTo("221.19");
        assertThat(resultado.getPagamento().getStatus()).isEqualTo(StatusPagamentoEnum.PENDENTE);
        assertThat(resultado.getStatus()).isEqualTo(StatusEnum.AGUARDANDO_PAGAMENTO);
    }

    @Test
    void pagamentoConfirmado_DeveAtualizarStatusParaPreparandoEnvio() {
        // Arrange
        Cliente cliente = criarCliente();
        Produto produto = criarProduto(1L, "Produto Teste", "Jonas Oliveira", "ACAO", 10, BigDecimal.valueOf(100));

        List<ItemProdutoPedido> itens = new ArrayList<>();
        itens.add(new ItemProdutoPedido(1L, produto, 2));

        Pedido pedido = new Pedido(null, LocalDate.now(), null, null, null, BigDecimal.valueOf(200), BigDecimal.valueOf(0),
                StatusEnum.AGUARDANDO_PAGAMENTO, cliente, itens, criarEndereco(cliente), 1L, null, null, null, null, null, null);

        // Mock DadosEmpresa
        DadosEmpresa dadosEmpresa = new DadosEmpresa(
                1L,
                "Rei dos Piratas LTDA",
                "Rei dos Piratas",
                "12345678901234",
                "contato@reidospiratas.com.br",
                "1133334444",
                "reidospiratas.com.br",
                "SP",
                "00000000000191",
                "4721100");

        // Mock Endereco Empresa
        Endereco enderecoEmpresa = new Endereco(
                1L,
                123,
                "12345678",
                "Avenida Brasil",
                "Centro",
                true,
                new Cidade(1L, "São Paulo", new Estado(1L, "São Paulo", "SP")),
                "Brasil",
                "BR",
                null);

        when(pedidoRepository.findById(1L)).thenReturn(pedido);
        when(pedidoRepository.update(any(Pedido.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(dadosEmpresaRepository.get()).thenReturn(dadosEmpresa);
        when(enderecoService.getEnderecoEmpresa()).thenReturn(enderecoEmpresa);
        when(enderecoService.findById(1L)).thenReturn(criarEndereco(cliente));

        // Envio criado no fornecedor
        EnvioCriado pedidoFreteResponse = new EnvioCriado(UUID.randomUUID(), "PROTOCOL123456", BigDecimal.valueOf(21.19), 6);

        when(gatewayFrete.criarEnvio(any())).thenReturn(pedidoFreteResponse);
        when(pedidoRepository.findById(1L)).thenReturn(pedido);

        // Act
        pedidoService.processarEventoCobranca(1L, eventoCobranca(TipoEventoPagamento.CONFIRMADA, 1L));

        // Assert
        verify(pedidoRepository, atLeastOnce()).update(pedido);
        assertThat(pedido.getStatus()).isEqualTo(StatusEnum.PREPARANDO_ENVIO);
    }


    @Test
    void cancelarPedido_DeveCancelarPedidoEDevolverEstoque() {
        // Arrange
        Cliente cliente = criarCliente();
        Produto produto = criarProduto(1L, "Produto Teste", "Jonas Oliveira", "ACAO", 8, BigDecimal.valueOf(100));

        List<ItemProdutoPedido> itens = new ArrayList<>();
        itens.add(new ItemProdutoPedido(produto, 2));

        Pedido pedido = new Pedido(1L, LocalDate.now(), null, null, null, BigDecimal.valueOf(200), BigDecimal.valueOf(0),
                StatusEnum.AGUARDANDO_PAGAMENTO, cliente, itens, criarEndereco(cliente), 1L, null, null, null, null, null, null);

        when(pedidoRepository.findById(1L)).thenReturn(pedido);
        when(pedidoRepository.update(any(Pedido.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        Pedido resultado = pedidoService.cancelarPedido(1L);

        // Assert
        verify(pedidoRepository, times(1)).findById(1L);
        verify(produtoRepository, times(1)).ajustarEstoque(any(), anyInt());
        verify(pedidoRepository, times(1)).update(pedido);
        assertThat(resultado.getStatus()).isEqualTo(StatusEnum.CANCELADO);
        assertThat(produto.getEstoque()).isEqualTo(10); // 8 + 2
    }

    @Test
    void cancelarPedido_DeveDevolverEstoqueDeMultiplosProdutos() {
        // Arrange
        Cliente cliente = criarCliente();
        Produto produto1 = criarProduto(1L, "Produto 1", "Jonas Oliveira", "ACAO", 8, BigDecimal.valueOf(100));
        Produto produto2 = criarProduto(2L, "Produto 2", "Eichiro Oda", "AVENTURA", 4, BigDecimal.valueOf(150));

        List<ItemProdutoPedido> itens = new ArrayList<>();
        itens.add(new ItemProdutoPedido(produto1, 2));
        itens.add(new ItemProdutoPedido(produto2, 1));

        Pedido pedido = new Pedido(1L, LocalDate.now(), null, null, null, BigDecimal.valueOf(200), BigDecimal.valueOf(0),
                StatusEnum.AGUARDANDO_PAGAMENTO, cliente, itens, criarEndereco(cliente), 1L, null, null, null, null, null, null);

        when(pedidoRepository.findById(1L)).thenReturn(pedido);
        when(pedidoRepository.update(any(Pedido.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        Pedido resultado = pedidoService.cancelarPedido(1L);

        // Assert
        verify(pedidoRepository, times(1)).findById(1L);
        verify(produtoRepository, times(2)).ajustarEstoque(any(), anyInt());
        verify(pedidoRepository, times(1)).update(pedido);
        assertThat(resultado.getStatus()).isEqualTo(StatusEnum.CANCELADO);
        assertThat(produto1.getEstoque()).isEqualTo(10);
        assertThat(produto2.getEstoque()).isEqualTo(5);
    }

    @Test
    void cancelarPedido_DeveLancarExcecaoQuandoJaEstaCancelado() {
        // Arrange
        Cliente cliente = criarCliente();
        Produto produto = criarProduto(1L, "Produto Teste", "Jonas Oliveira", "ACAO", 10, BigDecimal.valueOf(100));

        List<ItemProdutoPedido> itens = new ArrayList<>();
        itens.add(new ItemProdutoPedido(1L, produto, 2));

        Pedido pedido = new Pedido(null, LocalDate.now(), null, null, null, BigDecimal.valueOf(200), BigDecimal.valueOf(0),
                StatusEnum.CANCELADO, cliente, itens, criarEndereco(cliente), 1L, null, null, null, null, null, null);

        when(pedidoRepository.findById(1L)).thenReturn(pedido);

        // Act & Assert
        assertThatThrownBy(() -> pedidoService.cancelarPedido(1L))
                .isInstanceOf(WrongStatusException.class)
                .hasMessageContaining("O pedido já está cancelado");

        verify(pedidoRepository, times(1)).findById(1L);
        verify(produtoRepository, never()).ajustarEstoque(any(), anyInt());
        verify(pedidoRepository, never()).update(any(Pedido.class));
    }

    @Test
    void cancelarPedido_DeveLancarExcecaoQuandoJaFoiEntregue() {
        // Arrange
        Cliente cliente = criarCliente();
        Produto produto = criarProduto(1L, "Produto Teste", "Jonas Oliveira", "ACAO", 10, BigDecimal.valueOf(100));

        List<ItemProdutoPedido> itens = new ArrayList<>();
        itens.add(new ItemProdutoPedido(1L, produto, 2));

        Pedido pedido = new Pedido(null, LocalDate.now(), null, null, null, BigDecimal.valueOf(200), BigDecimal.valueOf(20),
                StatusEnum.ENTREGUE, cliente, itens, criarEndereco(cliente), 1L, null, null, null, null, null, null);

        when(pedidoRepository.findById(1L)).thenReturn(pedido);

        // Act & Assert
        assertThatThrownBy(() -> pedidoService.cancelarPedido(1L))
                .isInstanceOf(WrongStatusException.class)
                .hasMessageContaining("O pedido já foi entregue");

        verify(pedidoRepository, times(1)).findById(1L);
        verify(produtoRepository, never()).ajustarEstoque(any(), anyInt());
        verify(pedidoRepository, never()).update(any(Pedido.class));
    }

    // ---- Eventos de cobrança do cartão de crédito (Asaas) ----
    // Cartão: PAYMENT_CONFIRMED chega logo após a aprovação; PAYMENT_RECEIVED só quando o valor
    // é creditado (~30 dias depois), quando o pedido normalmente já foi enviado ou entregue.

    private Pedido pedidoDeCartaoAguardandoPagamento(Long id, int estoqueProduto, int quantidade) {
        Cliente cliente = criarCliente();
        Produto produto = criarProduto(1L, "Produto Teste", "Jonas Oliveira", "ACAO", estoqueProduto, BigDecimal.valueOf(100));
        List<ItemProdutoPedido> itens = new ArrayList<>();
        itens.add(new ItemProdutoPedido(1L, produto, quantidade));
        Pedido pedido = new Pedido(id, LocalDate.now(), null, null, null, BigDecimal.valueOf(221.19), BigDecimal.valueOf(21.19),
                StatusEnum.AGUARDANDO_PAGAMENTO, cliente, itens, criarEndereco(cliente), 1L, null, null, null, null, null, null);
        pedido.setPagamento(Pagamento.pendente(TipoPagamentoEnum.CREDIT_CARD));
        pedido.getPagamento().setIdCobranca("pay_000001");
        return pedido;
    }

    private void prepararCriacaoDeFrete() {
        DadosEmpresa dadosEmpresa = new DadosEmpresa(1L, "Rei dos Piratas LTDA", "Rei dos Piratas", "12345678901234",
                "contato@reidospiratas.com.br", "1133334444", "reidospiratas.com.br", "SP", "00000000000191", "4721100");
        Endereco enderecoEmpresa = new Endereco(1L, 123, "12345678", "Avenida Brasil", "Centro", true,
                new Cidade(1L, "São Paulo", new Estado(1L, "São Paulo", "SP")), "Brasil", "BR", null);
        when(dadosEmpresaRepository.get()).thenReturn(dadosEmpresa);
        when(enderecoService.getEnderecoEmpresa()).thenReturn(enderecoEmpresa);
        when(pedidoRepository.update(any(Pedido.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(gatewayFrete.criarEnvio(any())).thenReturn(new EnvioCriado(UUID.randomUUID(), "PROTOCOL123456", BigDecimal.valueOf(21.19), 6));
    }

    private EventoPagamento eventoCobranca(TipoEventoPagamento tipo, Long pedidoId) {
        return eventoCobranca(tipo, pedidoId, null);
    }

    @Test
    void processarEventoCobranca_PagamentoConfirmadoDoCartaoDeveLiberarPedidoParaEnvio() {
        // Arrange
        Pedido pedido = pedidoDeCartaoAguardandoPagamento(1L, 10, 2);
        when(pedidoRepository.findById(1L)).thenReturn(pedido);
        prepararCriacaoDeFrete();

        // Act
        pedidoService.processarEventoCobranca(1L, eventoCobranca(TipoEventoPagamento.CONFIRMADA, 1L));

        // Assert
        assertThat(pedido.getStatus()).isEqualTo(StatusEnum.PREPARANDO_ENVIO);
    }

    @Test
    void processarEventoCobranca_PagamentoRecebidoDePedidoJaLiberadoNaoDeveFalharNemCriarOutroFrete() {
        // Arrange
        Pedido pedido = pedidoDeCartaoAguardandoPagamento(1L, 10, 2);
        pedido.setStatus(StatusEnum.EM_TRANSITO);
        when(pedidoRepository.findById(1L)).thenReturn(pedido);

        // Act
        pedidoService.processarEventoCobranca(1L, eventoCobranca(TipoEventoPagamento.RECEBIDA, 1L));

        // Assert
        assertThat(pedido.getStatus()).isEqualTo(StatusEnum.EM_TRANSITO);
        verify(gatewayFrete, never()).criarEnvio(any());
    }

    @Test
    void processarEventoCobranca_CartaoRecusadoDeveCancelarPedidoEDevolverEstoque() {
        // Arrange
        Pedido pedido = pedidoDeCartaoAguardandoPagamento(1L, 8, 2);
        Produto produto = pedido.getProdutosAdicionados().getFirst().getProduto();
        when(pedidoRepository.findById(1L)).thenReturn(pedido);
        when(pedidoRepository.update(any(Pedido.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        pedidoService.processarEventoCobranca(1L, eventoCobranca(TipoEventoPagamento.RECUSADA, 1L));

        // Assert
        assertThat(pedido.getStatus()).isEqualTo(StatusEnum.CANCELADO);
        assertThat(produto.getEstoque()).isEqualTo(10); // 8 + 2
        verify(gatewayFrete, never()).criarEnvio(any());
    }

    // ---- Criação do pedido com cartão de crédito ----
    // Total dos cenários: 2 x R$ 100,00 + frete R$ 21,19 = R$ 221,19

    private final DadosCartaoCredito cartaoNovo = new DadosCartaoCredito("JOAO SILVA", "4111111111111234", "12", "2030", "987");

    private Pedido novoPedido(Produto produto, TipoPagamentoEnum tipoPagamento) {
        Cliente cliente = criarCliente();
        cliente.setIdCobranca("cus_000001");
        List<ItemProdutoPedido> itens = new ArrayList<>();
        itens.add(new ItemProdutoPedido(produto, 2));
        return new Pedido(cliente, criarEndereco(cliente), itens, 1L, tipoPagamento);
    }

    private void prepararCriacaoDoPedido(Pedido pedido) {
        when(freteService.calcularFreteProdutos(anyString(), any())).thenReturn(criarListaFretes(1L));
        when(pedidoRepository.create(any(Pedido.class))).thenAnswer(invocation -> {
            Pedido salvo = invocation.getArgument(0);
            salvo.setId(10L);
            return salvo;
        });
        when(pedidoRepository.findById(10L)).thenReturn(pedido);
        when(pedidoRepository.update(any(Pedido.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    /** Pagamento é salvo junto com o pedido (agregado), então o efeito observável é o último update. */
    private Pedido ultimoPedidoGravado() {
        ArgumentCaptor<Pedido> captor = ArgumentCaptor.forClass(Pedido.class);
        verify(pedidoRepository, atLeastOnce()).update(captor.capture());
        return captor.getAllValues().getLast();
    }

    private CartaoCliente prepararCartaoTokenizado() {
        CartaoCliente cartao = new CartaoCliente(50L, null, "tok_abc123", "1234", "VISA", true, LocalDateTime.now());
        when(cartaoService.obterOuTokenizar(any(), any(), any())).thenReturn(cartao);
        return cartao;
    }

    private Produto produtoComEstoque(int estoque) {
        return criarProduto(1L, "Produto Teste", "Jonas Oliveira", "ACAO", estoque, BigDecimal.valueOf(100));
    }

    @Test
    void fazerPedido_CartaoSemDadosDoCartaoDeveLancarRegraDeNegocioSemGravarPedido() {
        // Arrange
        Pedido pedido = novoPedido(produtoComEstoque(10), TipoPagamentoEnum.CREDIT_CARD);
        prepararCriacaoDoPedido(pedido);

        // Act & Assert
        assertThatThrownBy(() -> pedidoService.fazerPedido(pedido, null))
                .isInstanceOf(RegraDeNegocioException.class);
        verify(pedidoRepository, never()).create(any());
        verify(gatewayPagamento, never()).criarCobranca(any());
    }

    @Test
    void fazerPedido_CartaoComParcelamentoInvalidoDeveLancarRegraDeNegocioSemGravarPedido() {
        // Arrange
        Produto produto = produtoComEstoque(10);
        Pedido pedido = novoPedido(produto, TipoPagamentoEnum.CREDIT_CARD);
        prepararCriacaoDoPedido(pedido);

        // Act & Assert
        assertThatThrownBy(() -> pedidoService.fazerPedido(pedido, new PagamentoCartao(null, cartaoNovo, 4, "200.1.2.3")))
                .isInstanceOf(RegraDeNegocioException.class);
        verify(pedidoRepository, never()).create(any());
        verify(gatewayPagamento, never()).criarCobranca(any());
        assertThat(produto.getEstoque()).isEqualTo(10);
    }

    @Test
    void fazerPedido_CartaoDeveEnviarOIpDoCompradorNaCobranca() {
        // Arrange
        Pedido pedido = novoPedido(produtoComEstoque(10), TipoPagamentoEnum.CREDIT_CARD);
        prepararCriacaoDoPedido(pedido);
        prepararCartaoTokenizado();

        // Act
        pedidoService.fazerPedido(pedido, new PagamentoCartao(null, cartaoNovo, 1, "200.1.2.3"));

        // Assert
        ArgumentCaptor<SolicitacaoCobranca> captor = ArgumentCaptor.forClass(SolicitacaoCobranca.class);
        verify(gatewayPagamento).criarCobranca(captor.capture());
        assertThat(captor.getValue().ipRemoto()).isEqualTo("200.1.2.3");
    }

    @Test
    void fazerPedido_CartaoAVistaDeveCriarCobrancaComTokenDoCartao() {
        // Arrange
        Pedido pedido = novoPedido(produtoComEstoque(10), TipoPagamentoEnum.CREDIT_CARD);
        prepararCriacaoDoPedido(pedido);
        prepararCartaoTokenizado();

        // Act
        pedidoService.fazerPedido(pedido, new PagamentoCartao(null, cartaoNovo, 1, "200.1.2.3"));

        // Assert
        ArgumentCaptor<SolicitacaoCobranca> captor = ArgumentCaptor.forClass(SolicitacaoCobranca.class);
        verify(gatewayPagamento).criarCobranca(captor.capture());
        SolicitacaoCobranca request = captor.getValue();
        assertThat(request.idClienteExterno()).isEqualTo("cus_000001");
        assertThat(request.tipo()).isEqualTo(TipoPagamentoEnum.CREDIT_CARD);
        assertThat(request.tokenCartao()).isEqualTo("tok_abc123");
        assertThat(request.valor()).isEqualByComparingTo("221.19");
        assertThat(request.parcelas()).isEqualTo(1);
        assertThat(request.referenciaPedido()).isEqualTo("10");
    }

    @Test
    void fazerPedido_CartaoParceladoDeveEnviarQuantidadeDeParcelasEValorTotal() {
        // Arrange
        Pedido pedido = novoPedido(produtoComEstoque(10), TipoPagamentoEnum.CREDIT_CARD);
        prepararCriacaoDoPedido(pedido);
        prepararCartaoTokenizado();

        // Act
        pedidoService.fazerPedido(pedido, new PagamentoCartao(null, cartaoNovo, 3, "200.1.2.3"));

        // Assert
        ArgumentCaptor<SolicitacaoCobranca> captor = ArgumentCaptor.forClass(SolicitacaoCobranca.class);
        verify(gatewayPagamento).criarCobranca(captor.capture());
        assertThat(captor.getValue().parcelas()).isEqualTo(3);
        assertThat(captor.getValue().valor()).isEqualByComparingTo("221.19");
    }

    @Test
    void fazerPedido_CartaoAprovadoDeveGravarPagamentoConfirmado() {
        // Arrange
        Pedido pedido = novoPedido(produtoComEstoque(10), TipoPagamentoEnum.CREDIT_CARD);
        prepararCriacaoDoPedido(pedido);
        CartaoCliente cartao = prepararCartaoTokenizado();
        when(gatewayPagamento.criarCobranca(any())).thenReturn(cobrancaAprovada("pay_000001", new BigDecimal("219.20")));

        // Act
        Pedido resultado = pedidoService.fazerPedido(pedido, new PagamentoCartao(null, cartaoNovo, 2, "200.1.2.3"));

        // Assert
        Pagamento pagamento = ultimoPedidoGravado().getPagamento();
        assertThat(pagamento).isNotNull();
        assertThat(pagamento.getTipo()).isEqualTo(TipoPagamentoEnum.CREDIT_CARD);
        assertThat(pagamento.getStatus()).isEqualTo(StatusPagamentoEnum.CONFIRMADO);
        assertThat(pagamento.getIdCobranca()).isEqualTo("pay_000001");
        assertThat(pagamento.getValor()).isEqualByComparingTo("221.19");
        assertThat(pagamento.getValorLiquido()).isEqualByComparingTo("219.20");
        assertThat(pagamento.getParcelas()).isEqualTo(2);
        assertThat(pagamento.getCartao()).isSameAs(cartao);
        assertThat(pagamento.getDataCriacao()).isNotNull();
        assertThat(resultado.getStatus()).isEqualTo(StatusEnum.AGUARDANDO_PAGAMENTO);
    }

    @Test
    void fazerPedido_CartaoRecusadoDeveLancarErroGravarPagamentoRecusadoCancelarPedidoEDevolverEstoque() {
        // Arrange
        Produto produto = produtoComEstoque(10);
        Pedido pedido = novoPedido(produto, TipoPagamentoEnum.CREDIT_CARD);
        prepararCriacaoDoPedido(pedido);
        prepararCartaoTokenizado();
        when(gatewayPagamento.criarCobranca(any())).thenThrow(new PagamentoRecusadoException("Transação não autorizada"));

        // Act & Assert
        assertThatThrownBy(() -> pedidoService.fazerPedido(pedido, new PagamentoCartao(null, cartaoNovo, 1, "200.1.2.3")))
                .isInstanceOf(PagamentoRecusadoException.class)
                .hasMessageContaining("Transação não autorizada");

        Pedido gravado = ultimoPedidoGravado();
        assertThat(gravado.getPagamento()).isNotNull();
        assertThat(gravado.getPagamento().getStatus()).isEqualTo(StatusPagamentoEnum.RECUSADO);
        assertThat(gravado.getPagamento().getMotivoRecusa()).contains("Transação não autorizada");
        assertThat(gravado.getPagamento().getIdCobranca()).isNull();
        assertThat(gravado.getStatus()).isEqualTo(StatusEnum.CANCELADO);
        assertThat(produto.getEstoque()).isEqualTo(10); // baixado para 8 e devolvido
    }

    @Test
    void fazerPedido_PixSemPagamentoCartaoDeveCriarCobrancaPixSemTokenizar() {
        // Arrange
        Pedido pedido = novoPedido(produtoComEstoque(10), TipoPagamentoEnum.PIX);
        prepararCriacaoDoPedido(pedido);

        // Act
        Pedido resultado = pedidoService.fazerPedido(pedido, null);

        // Assert
        ArgumentCaptor<SolicitacaoCobranca> captor = ArgumentCaptor.forClass(SolicitacaoCobranca.class);
        verify(gatewayPagamento).criarCobranca(captor.capture());
        assertThat(captor.getValue().tipo()).isEqualTo(TipoPagamentoEnum.PIX);
        assertThat(captor.getValue().tokenCartao()).isNull();
        verify(cartaoService, never()).obterOuTokenizar(any(), any(), any());
        assertThat(resultado.getStatus()).isEqualTo(StatusEnum.AGUARDANDO_PAGAMENTO);
    }

    // ---- QR Code PIX ----

    @Test
    void obterQrCodeCobrancaPix_DeveConsultarPelaCobrancaDoPagamento() {
        // Arrange
        Pedido pedido = pedidoDoCliente(1L, criarCliente());
        pedido.setPagamento(Pagamento.pendente(TipoPagamentoEnum.PIX));
        pedido.getPagamento().setIdCobranca("pay_qr");
        when(pedidoRepository.findById(1L)).thenReturn(pedido);
        QrCodePix qrCode = new QrCodePix(true, "base64", "copia-e-cola", LocalDateTime.now(), null);
        when(gatewayPagamento.obterQrCodePix("pay_qr")).thenReturn(qrCode);

        // Act
        QrCodePix resultado = pedidoService.obterQrCodeCobrancaPix(1L);

        // Assert
        assertThat(resultado).isSameAs(qrCode);
    }

    @Test
    void obterQrCodeCobrancaPix_SemCobrancaNoPagamentoDeveLancarRegraDeNegocio() {
        // Arrange
        Pedido pedido = pedidoDoCliente(1L, criarCliente());
        pedido.setPagamento(Pagamento.pendente(TipoPagamentoEnum.PIX));
        when(pedidoRepository.findById(1L)).thenReturn(pedido);

        // Act & Assert
        assertThatThrownBy(() -> pedidoService.obterQrCodeCobrancaPix(1L))
                .isInstanceOf(RegraDeNegocioException.class);
        verify(gatewayPagamento, never()).obterQrCodePix(any());
    }

    // ---- Status do pagamento nos eventos do Asaas ----

    private EventoPagamento eventoCobranca(TipoEventoPagamento tipo, Long pedidoId, String motivoRecusa) {
        return new EventoPagamento("evt_000002", tipo, "PAYMENT_" + tipo.name(), LocalDateTime.now(),
                "pay_000001", pedidoId, motivoRecusa);
    }

    @Test
    void processarEventoCobranca_PagamentoConfirmadoDeveMarcarPagamentoComoConfirmado() {
        // Arrange
        Pedido pedido = pedidoDeCartaoAguardandoPagamento(1L, 10, 2);
        when(pedidoRepository.findById(1L)).thenReturn(pedido);
        prepararCriacaoDeFrete();

        // Act
        pedidoService.processarEventoCobranca(1L, eventoCobranca(TipoEventoPagamento.CONFIRMADA, 1L));

        // Assert
        assertThat(pedido.getPagamento().getStatus()).isEqualTo(StatusPagamentoEnum.CONFIRMADO);
        assertThat(pedido.getPagamento().getDataConfirmacao()).isNotNull();
    }

    @Test
    void processarEventoCobranca_PagamentoRecebidoDeveMarcarPagamentoComoRecebidoMesmoComPedidoJaEnviado() {
        // Arrange
        Pedido pedido = pedidoDeCartaoAguardandoPagamento(1L, 10, 2);
        pedido.setStatus(StatusEnum.EM_TRANSITO);
        when(pedidoRepository.findById(1L)).thenReturn(pedido);
        when(pedidoRepository.update(any(Pedido.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        pedidoService.processarEventoCobranca(1L, eventoCobranca(TipoEventoPagamento.RECEBIDA, 1L));

        // Assert
        assertThat(ultimoPedidoGravado().getPagamento().getStatus()).isEqualTo(StatusPagamentoEnum.RECEBIDO);
        assertThat(pedido.getStatus()).isEqualTo(StatusEnum.EM_TRANSITO);
    }

    @Test
    void processarEventoCobranca_CartaoRecusadoDeveMarcarPagamentoRecusadoComOMotivo() {
        // Arrange
        Pedido pedido = pedidoDeCartaoAguardandoPagamento(1L, 8, 2);
        when(pedidoRepository.findById(1L)).thenReturn(pedido);
        when(pedidoRepository.update(any(Pedido.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        pedidoService.processarEventoCobranca(1L, eventoCobranca(TipoEventoPagamento.RECUSADA, 1L, "Saldo insuficiente"));

        // Assert
        Pagamento pagamento = ultimoPedidoGravado().getPagamento();
        assertThat(pagamento.getStatus()).isEqualTo(StatusPagamentoEnum.RECUSADO);
        assertThat(pagamento.getMotivoRecusa()).isEqualTo("Saldo insuficiente");
    }

    @Test
    void processarEventoCobranca_RecusaDePedidoJaCanceladoNaoDeveFalharNemDevolverEstoqueDeNovo() {
        // Arrange: recusa síncrona já cancelou o pedido; o webhook chega depois
        Pedido pedido = pedidoDeCartaoAguardandoPagamento(1L, 10, 2);
        pedido.setStatus(StatusEnum.CANCELADO);
        Produto produto = pedido.getProdutosAdicionados().getFirst().getProduto();
        when(pedidoRepository.findById(1L)).thenReturn(pedido);

        // Act
        pedidoService.processarEventoCobranca(1L, eventoCobranca(TipoEventoPagamento.RECUSADA, 1L));

        // Assert
        assertThat(pedido.getStatus()).isEqualTo(StatusEnum.CANCELADO);
        assertThat(produto.getEstoque()).isEqualTo(10);
        verify(produtoRepository, never()).ajustarEstoque(any(), anyInt());
    }

    @Test
    void fazerPedido_CartaoEmAnaliseDeRiscoDeveManterPagamentoPendente() {
        // Arrange
        Pedido pedido = novoPedido(produtoComEstoque(10), TipoPagamentoEnum.CREDIT_CARD);
        prepararCriacaoDoPedido(pedido);
        prepararCartaoTokenizado();
        when(gatewayPagamento.criarCobranca(any())).thenReturn(cobrancaCriada("pay_000001", new BigDecimal("219.20")));

        // Act
        pedidoService.fazerPedido(pedido, new PagamentoCartao(null, cartaoNovo, 1, "200.1.2.3"));

        // Assert
        Pagamento pagamento = ultimoPedidoGravado().getPagamento();
        assertThat(pagamento.getStatus()).isEqualTo(StatusPagamentoEnum.PENDENTE);
        assertThat(pagamento.getIdCobranca()).isEqualTo("pay_000001");
    }

    // ---- Data de entrega no fuso da loja ----

    @Test
    void rastreioPedidoWebhook_EntregueDeveMarcarEntregueComADataDoEvento() {
        // Arrange: a conversão de UTC para o fuso da loja é do tradutor (TradutorEventoRastreioTest)
        Pedido pedido = pedidoDoCliente(1L, criarCliente());
        pedido.setStatus(StatusEnum.EM_TRANSITO);
        when(pedidoRepository.update(any(Pedido.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        pedidoService.rastreioPedidoWebhook(pedido, new EventoRastreio(TipoEventoRastreio.ENTREGUE, "order.delivered",
                UUID.randomUUID(), "delivered", "PROTOCOLO", "TRACK123", "https://example.com/tracking", LocalDate.of(2026, 10, 23)));

        // Assert
        assertThat(pedido.getStatus()).isEqualTo(StatusEnum.ENTREGUE);
        assertThat(pedido.getDataEntrega()).isEqualTo(LocalDate.of(2026, 10, 23));
        assertThat(pedido.getTracking()).isEqualTo("TRACK123");
    }

    // ---- E-mails de rastreio (postado e entregue) ----

    private EventoRastreio eventoRastreio(TipoEventoRastreio tipo, String codigo, String url, LocalDate dataEntrega) {
        return new EventoRastreio(tipo, "order." + tipo.name().toLowerCase(), UUID.randomUUID(), "status", "PROTOCOLO",
                codigo, url, dataEntrega);
    }

    private Pedido pedidoNoStatus(StatusEnum status) {
        Pedido pedido = pedidoDoCliente(1L, criarCliente());
        pedido.setStatus(status);
        when(pedidoRepository.update(any(Pedido.class))).thenAnswer(invocation -> invocation.getArgument(0));
        return pedido;
    }

    /** No fluxo normal o pedido chega à postagem em AGUARDANDO_POSTAGEM (organizar → etiqueta → postagem). */
    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.EnumSource(value = StatusEnum.class,
            names = {"PREPARANDO_ENVIO", "AGUARDANDO_GERACAO_ETIQUETA", "AGUARDANDO_POSTAGEM"})
    void rastreioPedidoWebhook_PostadoDevolveEmailDeAcompanhamentoComORastreio(StatusEnum statusAntesDaPostagem) {
        Pedido pedido = pedidoNoStatus(statusAntesDaPostagem);

        EfeitosRastreio efeitos = pedidoService.rastreioPedidoWebhook(pedido,
                eventoRastreio(TipoEventoRastreio.POSTADO, "BR123", "https://rastreio.test/BR123", null));

        SolicitacaoEmail email = efeitos.email();
        assertThat(email.destinatario()).isSameAs(pedido.getCliente());
        assertThat(email.tipo()).isEqualTo(TipoEmailEnum.ACOMPANHAMENTO_PEDIDO);
        assertThat(email.pedidoId()).isEqualTo(1L);
        assertThat(email.assunto()).isEqualTo("Pedido nº 1 enviado");
        assertThat(email.variaveis())
                .containsEntry("numeroPedido", 1L)
                .containsEntry("situacao", "Pedido enviado")
                .containsEntry("codigoRastreio", "BR123")
                .containsEntry("linkRastreio", "https://rastreio.test/BR123")
                .containsEntry("linkPedido", "https://loja.test/web/conta/pedidos/1");
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.EnumSource(value = StatusEnum.class, names = {"EM_TRANSITO", "ENTREGUE", "CANCELADO"})
    void rastreioPedidoWebhook_PostadoComPedidoJaEnviadoNaoDevolveEmail(StatusEnum status) {
        Pedido pedido = pedidoNoStatus(status);

        EfeitosRastreio efeitos = pedidoService.rastreioPedidoWebhook(pedido,
                eventoRastreio(TipoEventoRastreio.POSTADO, "BR123", null, null));

        assertThat(efeitos.email()).isNull();
    }

    /** Evento fora de ordem (postado depois do entregue) não pode fazer o status voltar. */
    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.EnumSource(value = StatusEnum.class, names = {"ENTREGUE", "CANCELADO"})
    void rastreioPedidoWebhook_PostadoAtrasadoNaoRegrideOStatus(StatusEnum status) {
        Pedido pedido = pedidoNoStatus(status);

        pedidoService.rastreioPedidoWebhook(pedido, eventoRastreio(TipoEventoRastreio.POSTADO, "BR123", null, null));

        assertThat(pedido.getStatus()).isEqualTo(status);
    }

    @Test
    void rastreioPedidoWebhook_EntregueDevolveEmailDeEntregaComADataDoEvento() {
        Pedido pedido = pedidoNoStatus(StatusEnum.EM_TRANSITO);

        EfeitosRastreio efeitos = pedidoService.rastreioPedidoWebhook(pedido,
                eventoRastreio(TipoEventoRastreio.ENTREGUE, "BR123", null, LocalDate.of(2026, 10, 23)));

        SolicitacaoEmail email = efeitos.email();
        assertThat(email.destinatario()).isSameAs(pedido.getCliente());
        assertThat(email.tipo()).isEqualTo(TipoEmailEnum.ENTREGA_PEDIDO);
        assertThat(email.pedidoId()).isEqualTo(1L);
        assertThat(email.assunto()).isEqualTo("Pedido nº 1 entregue");
        assertThat(email.variaveis())
                .containsEntry("numeroPedido", 1L)
                .containsEntry("dataEntrega", LocalDate.of(2026, 10, 23))
                .containsEntry("linkPedido", "https://loja.test/web/conta/pedidos/1");
    }

    @Test
    void rastreioPedidoWebhook_EntregueSemDataUsaODiaDeHojeNaLojaNoEmail() {
        Pedido pedido = pedidoNoStatus(StatusEnum.EM_TRANSITO);

        EfeitosRastreio efeitos = pedidoService.rastreioPedidoWebhook(pedido,
                eventoRastreio(TipoEventoRastreio.ENTREGUE, "BR123", null, null));

        assertThat(efeitos.email().variaveis())
                .containsEntry("dataEntrega", LocalDate.now(java.time.ZoneId.of("America/Sao_Paulo")));
    }

    @Test
    void rastreioPedidoWebhook_EntregueRepetidoNaoDevolveEmail() {
        Pedido pedido = pedidoNoStatus(StatusEnum.ENTREGUE);

        EfeitosRastreio efeitos = pedidoService.rastreioPedidoWebhook(pedido,
                eventoRastreio(TipoEventoRastreio.ENTREGUE, "BR123", null, LocalDate.of(2026, 10, 23)));

        assertThat(efeitos.email()).isNull();
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.EnumSource(value = TipoEventoRastreio.class, names = {"POSTADO", "ENTREGUE"},
            mode = org.junit.jupiter.params.provider.EnumSource.Mode.EXCLUDE)
    void rastreioPedidoWebhook_OutrosEventosNaoDevolvemEmail(TipoEventoRastreio tipo) {
        Pedido pedido = pedidoNoStatus(StatusEnum.EM_TRANSITO);

        EfeitosRastreio efeitos = pedidoService.rastreioPedidoWebhook(pedido, eventoRastreio(tipo, "BR123", null, null));

        assertThat(efeitos.email()).isNull();
    }

    // ---- Boleto ----

    private static final java.time.ZoneId FUSO_LOJA = java.time.ZoneId.of("America/Sao_Paulo");

    @Test
    void fazerPedido_BoletoDeveCriarCobrancaComValorVencimentoECancelamentoDoRegistro() {
        // Arrange
        Pedido pedido = novoPedido(produtoComEstoque(10), TipoPagamentoEnum.BOLETO);
        prepararCriacaoDoPedido(pedido);

        // Act
        pedidoService.fazerPedido(pedido);

        // Assert
        ArgumentCaptor<SolicitacaoCobranca> captor = ArgumentCaptor.forClass(SolicitacaoCobranca.class);
        verify(gatewayPagamento).criarCobranca(captor.capture());
        SolicitacaoCobranca request = captor.getValue();
        assertThat(request.tipo()).isEqualTo(TipoPagamentoEnum.BOLETO);
        assertThat(request.valor()).isEqualByComparingTo("221.19");
        assertThat(request.vencimento()).isEqualTo(LocalDate.now(FUSO_LOJA).plusDays(3));
        assertThat(request.diasCancelamentoRegistro()).isEqualTo(1);
        assertThat(request.ipRemoto()).isNull();
        assertThat(request.tokenCartao()).isNull();
        assertThat(request.referenciaPedido()).isEqualTo("10");
    }

    @Test
    void fazerPedido_BoletoDeveGuardarIdUrlEVencimentoComPagamentoPendente() {
        // Arrange
        Pedido pedido = novoPedido(produtoComEstoque(10), TipoPagamentoEnum.BOLETO);
        prepararCriacaoDoPedido(pedido);
        when(gatewayPagamento.criarCobranca(any())).thenReturn(cobrancaDeBoleto("pay_boleto", "https://sandbox.asaas.com/b/pdf/pay_boleto"));

        // Act
        Pedido resultado = pedidoService.fazerPedido(pedido);

        // Assert
        Pagamento pagamento = resultado.getPagamento();
        assertThat(pagamento.getIdCobranca()).isEqualTo("pay_boleto");
        assertThat(pagamento.getUrlBoleto()).isEqualTo("https://sandbox.asaas.com/b/pdf/pay_boleto");
        assertThat(pagamento.getDataVencimento()).isEqualTo(LocalDate.now(FUSO_LOJA).plusDays(3));
        assertThat(pagamento.getStatus()).isEqualTo(StatusPagamentoEnum.PENDENTE);
        assertThat(resultado.getStatus()).isEqualTo(StatusEnum.AGUARDANDO_PAGAMENTO);
    }

    @Test
    void fazerPedido_BoletoUsaOsDiasDeVencimentoConfigurados() {
        // Arrange
        PedidoService servico = servicoComBoletoVencendoEm(5);
        Pedido pedido = novoPedido(produtoComEstoque(10), TipoPagamentoEnum.BOLETO);
        prepararCriacaoDoPedido(pedido);

        // Act
        servico.fazerPedido(pedido);

        // Assert
        ArgumentCaptor<SolicitacaoCobranca> captor = ArgumentCaptor.forClass(SolicitacaoCobranca.class);
        verify(gatewayPagamento).criarCobranca(captor.capture());
        assertThat(captor.getValue().vencimento()).isEqualTo(LocalDate.now(FUSO_LOJA).plusDays(5));
    }

    private Pedido pedidoDeBoletoComCobranca() {
        Pedido pedido = pedidoDoCliente(1L, criarCliente());
        pedido.setPagamento(Pagamento.pendente(TipoPagamentoEnum.BOLETO));
        pedido.getPagamento().setIdCobranca("pay_boleto");
        pedido.getPagamento().setUrlBoleto("https://sandbox.asaas.com/b/pdf/pay_boleto");
        pedido.getPagamento().setDataVencimento(LocalDate.of(2026, 11, 2));
        return pedido;
    }

    @Test
    void obterBoleto_DeveRetornarLinhaDigitavelCodigoDeBarrasUrlEVencimento() {
        // Arrange
        when(pedidoRepository.findById(1L)).thenReturn(pedidoDeBoletoComCobranca());
        when(gatewayPagamento.obterLinhaDigitavel("pay_boleto")).thenReturn(
                new LinhaDigitavel("00190000090123456789012345678901234567890123", "00191234500000221190000001234567890123456789"));

        // Act
        DadosBoleto boleto = pedidoService.obterBoleto(1L);

        // Assert
        assertThat(boleto.linhaDigitavel()).isEqualTo("00190000090123456789012345678901234567890123");
        assertThat(boleto.codigoBarras()).isEqualTo("00191234500000221190000001234567890123456789");
        assertThat(boleto.urlBoleto()).isEqualTo("https://sandbox.asaas.com/b/pdf/pay_boleto");
        assertThat(boleto.dataVencimento()).isEqualTo(LocalDate.of(2026, 11, 2));
    }

    @Test
    void obterBoleto_PedidoQueNaoEhBoletoDeveLancarRegraDeNegocio() {
        // Arrange
        Pedido pedido = pedidoDoCliente(1L, criarCliente());
        pedido.setPagamento(Pagamento.pendente(TipoPagamentoEnum.PIX));
        pedido.getPagamento().setIdCobranca("pay_pix");
        when(pedidoRepository.findById(1L)).thenReturn(pedido);

        // Act & Assert
        assertThatThrownBy(() -> pedidoService.obterBoleto(1L)).isInstanceOf(RegraDeNegocioException.class);
        verify(gatewayPagamento, never()).obterLinhaDigitavel(any());
    }

    @Test
    void obterBoleto_SemCobrancaDeveLancarRegraDeNegocio() {
        // Arrange
        Pedido pedido = pedidoDoCliente(1L, criarCliente());
        pedido.setPagamento(Pagamento.pendente(TipoPagamentoEnum.BOLETO));
        when(pedidoRepository.findById(1L)).thenReturn(pedido);

        // Act & Assert
        assertThatThrownBy(() -> pedidoService.obterBoleto(1L)).isInstanceOf(RegraDeNegocioException.class);
        verify(gatewayPagamento, never()).obterLinhaDigitavel(any());
    }

    // ---- Cobrança vencida (boleto e PIX) ----

    private Pedido pedidoAguardandoPagamento(TipoPagamentoEnum tipo, int estoqueProduto) {
        Pedido pedido = pedidoDeCartaoAguardandoPagamento(1L, estoqueProduto, 2);
        pedido.setPagamento(Pagamento.pendente(tipo));
        pedido.getPagamento().setIdCobranca("pay_000001");
        return pedido;
    }

    @ParameterizedTest
    @org.junit.jupiter.params.provider.EnumSource(value = TipoPagamentoEnum.class, names = {"BOLETO", "PIX"})
    void processarEventoCobranca_VencidaDeveCancelarPedidoDevolverEstoqueECancelarPagamento(TipoPagamentoEnum tipo) {
        // Arrange
        Pedido pedido = pedidoAguardandoPagamento(tipo, 8);
        Produto produto = pedido.getProdutosAdicionados().getFirst().getProduto();
        when(pedidoRepository.findById(1L)).thenReturn(pedido);
        when(pedidoRepository.update(any(Pedido.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        pedidoService.processarEventoCobranca(1L, eventoCobranca(TipoEventoPagamento.VENCIDA, 1L));

        // Assert
        Pedido gravado = ultimoPedidoGravado();
        assertThat(gravado.getStatus()).isEqualTo(StatusEnum.CANCELADO);
        assertThat(gravado.getPagamento().getStatus()).isEqualTo(StatusPagamentoEnum.CANCELADO);
        assertThat(produto.getEstoque()).isEqualTo(10); // 8 + 2
    }

    @Test
    void processarEventoCobranca_VencidaDePedidoJaCanceladoNaoFazNada() {
        // Arrange
        Pedido pedido = pedidoAguardandoPagamento(TipoPagamentoEnum.BOLETO, 10);
        pedido.setStatus(StatusEnum.CANCELADO);
        when(pedidoRepository.findById(1L)).thenReturn(pedido);

        // Act
        pedidoService.processarEventoCobranca(1L, eventoCobranca(TipoEventoPagamento.VENCIDA, 1L));

        // Assert
        verify(produtoRepository, never()).ajustarEstoque(any(), anyInt());
        verify(pedidoRepository, never()).update(any());
    }

    @Test
    void processarEventoCobranca_VencidaDePedidoJaPagoNaoFazNada() {
        // Arrange
        Pedido pedido = pedidoAguardandoPagamento(TipoPagamentoEnum.BOLETO, 10);
        pedido.setStatus(StatusEnum.PREPARANDO_ENVIO);
        when(pedidoRepository.findById(1L)).thenReturn(pedido);

        // Act
        pedidoService.processarEventoCobranca(1L, eventoCobranca(TipoEventoPagamento.VENCIDA, 1L));

        // Assert
        assertThat(pedido.getStatus()).isEqualTo(StatusEnum.PREPARANDO_ENVIO);
        verify(produtoRepository, never()).ajustarEstoque(any(), anyInt());
        verify(pedidoRepository, never()).update(any());
    }

    // ---- Pagamento depois do cancelamento (compensação atrasada) ----

    @Test
    void processarEventoCobranca_PagamentoDePedidoCanceladoRegistraRecebidoSemReativarEEstornaAutomaticamente() {
        // Arrange: boleto pago depois do cancelamento (antes: log de erro pedindo estorno manual)
        Pedido pedido = pedidoAguardandoPagamento(TipoPagamentoEnum.BOLETO, 10);
        pedido.setStatus(StatusEnum.CANCELADO);
        pedido.getPagamento().setValor(new BigDecimal("221.19"));
        Produto produto = pedido.getProdutosAdicionados().getFirst().getProduto();
        when(pedidoRepository.findById(1L)).thenReturn(pedido);
        when(pedidoRepository.update(any(Pedido.class))).thenAnswer(invocation -> invocation.getArgument(0));
        List<Boolean> estornouEmTransacao = new ArrayList<>();
        when(estornoPagamentoService.estornar(eq(1L), any(), any())).thenAnswer(inv -> {
            estornouEmTransacao.add(executor.dentroDeTransacao);
            java.util.function.Function<Pedido, Estorno> registrar = inv.getArgument(1);
            registrar.apply(pedido);
            return pedido;
        });

        // Act
        pedidoService.processarEventoCobranca(1L, eventoCobranca(TipoEventoPagamento.RECEBIDA, 1L));

        // Assert
        assertThat(pedido.getStatus()).isEqualTo(StatusEnum.CANCELADO);
        assertThat(pedido.getPagamento().getStatus()).isEqualTo(StatusPagamentoEnum.RECEBIDO);
        assertThat(produto.getEstoque()).isEqualTo(10);
        verify(gatewayFrete, never()).criarEnvio(any());
        verify(estornoPagamentoService).estornar(eq(1L), any(), eq("Pagamento recebido após o cancelamento do pedido 1"));
        assertThat(estornouEmTransacao).containsExactly(false);
        assertThat(pedido.getPagamento().getEstornos()).singleElement().satisfies(estorno -> {
            assertThat(estorno.getOrigem()).isEqualTo(OrigemEstornoEnum.CANCELAMENTO);
            assertThat(estorno.getValor()).isEqualByComparingTo(pedido.getPagamento().getValor());
        });
    }

    @Test
    void processarEventoCobranca_NovoEventoDePagamentoDePedidoCanceladoJaEmEstornoNaoEstornaDeNovo() {
        // Arrange: cartão — CONFIRMED gerou o estorno; o RECEIVED chega ~30 dias depois
        Pedido pedido = pedidoAguardandoPagamento(TipoPagamentoEnum.CREDIT_CARD, 10);
        pedido.setStatus(StatusEnum.CANCELADO);
        pedido.getPagamento().setValor(new BigDecimal("221.19"));
        pedido.getPagamento().setStatus(StatusPagamentoEnum.CONFIRMADO);
        pedido.getPagamento().solicitarEstorno(OrigemEstornoEnum.CANCELAMENTO, null, new BigDecimal("221.19"))
                .setStatus(StatusEstornoEnum.EM_ANDAMENTO);
        when(pedidoRepository.findById(1L)).thenReturn(pedido);
        when(pedidoRepository.update(any(Pedido.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        pedidoService.processarEventoCobranca(1L, eventoCobranca(TipoEventoPagamento.RECEBIDA, 1L));

        // Assert
        verifyNoInteractions(estornoPagamentoService);
        assertThat(pedido.getPagamento().getEstornos()).hasSize(1);
    }

    @Test
    void processarEventoCobranca_PagamentoJaEstornadoNaoVoltaParaRecebido() {
        // Arrange: evento de pagamento atrasado depois do estorno concluído
        Pedido pedido = pedidoAguardandoPagamento(TipoPagamentoEnum.PIX, 10);
        pedido.setStatus(StatusEnum.CANCELADO);
        pedido.getPagamento().setValor(new BigDecimal("221.19"));
        pedido.getPagamento().setStatus(StatusPagamentoEnum.RECEBIDO);
        Estorno estorno = pedido.getPagamento().solicitarEstorno(OrigemEstornoEnum.CANCELAMENTO, null, new BigDecimal("221.19"));
        pedido.getPagamento().concluirEstorno(estorno);
        when(pedidoRepository.findById(1L)).thenReturn(pedido);
        when(pedidoRepository.update(any(Pedido.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        pedidoService.processarEventoCobranca(1L, eventoCobranca(TipoEventoPagamento.RECEBIDA, 1L));

        // Assert
        assertThat(pedido.getPagamento().getStatus()).isEqualTo(StatusPagamentoEnum.ESTORNADO);
        verifyNoInteractions(estornoPagamentoService);
    }

    // ---- Cartão: cobrança fora da transação (T1 grava o pedido -> cobra sem transação -> T2 registra) ----

    /** Pedido como relido do banco depois do commit da T1: outra instância, mesmo id. */
    private Pedido pedidoRelidoDoBanco(StatusEnum status, StatusPagamentoEnum statusPagamento) {
        Pedido relido = novoPedido(produtoComEstoque(8), TipoPagamentoEnum.CREDIT_CARD);
        relido.setId(10L);
        relido.setStatus(status);
        relido.getPagamento().setStatus(statusPagamento);
        when(pedidoRepository.findById(10L)).thenReturn(relido);
        return relido;
    }

    @Test
    void fazerPedido_CartaoDeveCobrarForaDeTransacao() {
        // Arrange
        Pedido pedido = novoPedido(produtoComEstoque(10), TipoPagamentoEnum.CREDIT_CARD);
        prepararCriacaoDoPedido(pedido);
        prepararCartaoTokenizado();
        List<Boolean> cobrouDentroDeTransacao = new ArrayList<>();
        when(gatewayPagamento.criarCobranca(any())).thenAnswer(inv -> {
            cobrouDentroDeTransacao.add(executor.dentroDeTransacao);
            return cobrancaAprovada("pay_000001", new BigDecimal("219.20"));
        });

        // Act
        pedidoService.fazerPedido(pedido, new PagamentoCartao(null, cartaoNovo, 1, "200.1.2.3"));

        // Assert
        assertThat(cobrouDentroDeTransacao).containsExactly(false);
    }

    @Test
    void fazerPedido_CartaoDeveGravarOPedidoEmTransacaoAntesDeCobrar() {
        // Arrange
        Pedido pedido = novoPedido(produtoComEstoque(10), TipoPagamentoEnum.CREDIT_CARD);
        prepararCriacaoDoPedido(pedido);
        prepararCartaoTokenizado();
        List<Boolean> gravouDentroDeTransacao = new ArrayList<>();
        when(pedidoRepository.create(any(Pedido.class))).thenAnswer(inv -> {
            gravouDentroDeTransacao.add(executor.dentroDeTransacao);
            Pedido salvo = inv.getArgument(0);
            salvo.setId(10L);
            return salvo;
        });

        // Act
        pedidoService.fazerPedido(pedido, new PagamentoCartao(null, cartaoNovo, 1, "200.1.2.3"));

        // Assert
        assertThat(gravouDentroDeTransacao).containsExactly(true);
        var ordem = inOrder(pedidoRepository, gatewayPagamento);
        ordem.verify(pedidoRepository).create(any());
        ordem.verify(gatewayPagamento).criarCobranca(any());
    }

    @Test
    void fazerPedido_CartaoAprovadoDeveRegistrarOResultadoNoPedidoRelidoDoBanco() {
        // Arrange
        Pedido pedido = novoPedido(produtoComEstoque(10), TipoPagamentoEnum.CREDIT_CARD);
        prepararCriacaoDoPedido(pedido);
        CartaoCliente cartao = prepararCartaoTokenizado();
        Pedido relido = pedidoRelidoDoBanco(StatusEnum.AGUARDANDO_PAGAMENTO, StatusPagamentoEnum.PENDENTE);
        when(gatewayPagamento.criarCobranca(any())).thenReturn(cobrancaAprovada("pay_000001", new BigDecimal("219.20")));
        List<Boolean> registrouDentroDeTransacao = new ArrayList<>();
        when(pedidoRepository.update(any(Pedido.class))).thenAnswer(inv -> {
            registrouDentroDeTransacao.add(executor.dentroDeTransacao);
            return inv.getArgument(0);
        });

        // Act
        Pedido resultado = pedidoService.fazerPedido(pedido, new PagamentoCartao(null, cartaoNovo, 1, "200.1.2.3"));

        // Assert
        assertThat(ultimoPedidoGravado()).isSameAs(relido);
        assertThat(registrouDentroDeTransacao).containsOnly(true);
        assertThat(relido.getPagamento().getStatus()).isEqualTo(StatusPagamentoEnum.CONFIRMADO);
        assertThat(relido.getPagamento().getIdCobranca()).isEqualTo("pay_000001");
        assertThat(relido.getPagamento().getValorLiquido()).isEqualByComparingTo("219.20");
        assertThat(relido.getPagamento().getCartao()).isSameAs(cartao);
        assertThat(resultado).isSameAs(relido);
    }

    @Test
    void fazerPedido_CartaoComEventoDeConfirmacaoAntesDoRegistroNaoDeveVoltarOStatusDoPedido() {
        // Arrange: o webhook liberou o pedido enquanto a resposta da cobrança voltava
        Pedido pedido = novoPedido(produtoComEstoque(10), TipoPagamentoEnum.CREDIT_CARD);
        prepararCriacaoDoPedido(pedido);
        prepararCartaoTokenizado();
        Pedido relido = pedidoRelidoDoBanco(StatusEnum.PREPARANDO_ENVIO, StatusPagamentoEnum.RECEBIDO);
        relido.getPagamento().setIdCobranca("pay_000001");
        when(gatewayPagamento.criarCobranca(any())).thenReturn(cobrancaAprovada("pay_000001", new BigDecimal("219.20")));

        // Act
        pedidoService.fazerPedido(pedido, new PagamentoCartao(null, cartaoNovo, 1, "200.1.2.3"));

        // Assert
        assertThat(relido.getStatus()).isEqualTo(StatusEnum.PREPARANDO_ENVIO);
        assertThat(relido.getPagamento().getStatus()).isEqualTo(StatusPagamentoEnum.RECEBIDO);
        assertThat(relido.getPagamento().getIdCobranca()).isEqualTo("pay_000001");
    }

    @Test
    void fazerPedido_CartaoSemRespostaDoFornecedorDeveManterPedidoPendenteSemRepetirACobranca() {
        // Arrange
        Produto produto = produtoComEstoque(10);
        Pedido pedido = novoPedido(produto, TipoPagamentoEnum.CREDIT_CARD);
        prepararCriacaoDoPedido(pedido);
        prepararCartaoTokenizado();
        when(gatewayPagamento.criarCobranca(any())).thenThrow(
                new br.com.fiap.rei_dos_piratas.domain.exceptions.CobrancaSemRespostaException("sem resposta"));

        // Act
        Pedido resultado = pedidoService.fazerPedido(pedido, new PagamentoCartao(null, cartaoNovo, 1, "200.1.2.3"));

        // Assert
        assertThat(resultado.getStatus()).isEqualTo(StatusEnum.AGUARDANDO_PAGAMENTO);
        assertThat(resultado.getPagamento().getStatus()).isEqualTo(StatusPagamentoEnum.PENDENTE);
        assertThat(resultado.getPagamento().getIdCobranca()).isNull();
        assertThat(produto.getEstoque()).isEqualTo(8); // reservado até o evento do Asaas
        verify(gatewayPagamento, times(1)).criarCobranca(any());
    }

    @Test
    void fazerPedido_CartaoComErroDoFornecedorDeveCancelarPedidoDevolverEstoqueEPropagar() {
        // Arrange: o Asaas respondeu com erro que não é recusa -> a cobrança certamente não existe
        Produto produto = produtoComEstoque(10);
        Pedido pedido = novoPedido(produto, TipoPagamentoEnum.CREDIT_CARD);
        prepararCriacaoDoPedido(pedido);
        prepararCartaoTokenizado();
        when(gatewayPagamento.criarCobranca(any())).thenThrow(
                new br.com.fiap.rei_dos_piratas.domain.exceptions.ApiExternaException("Erro no Asaas"));

        // Act & Assert
        assertThatThrownBy(() -> pedidoService.fazerPedido(pedido, new PagamentoCartao(null, cartaoNovo, 1, "200.1.2.3")))
                .isInstanceOf(br.com.fiap.rei_dos_piratas.domain.exceptions.ApiExternaException.class);
        Pedido gravado = ultimoPedidoGravado();
        assertThat(gravado.getStatus()).isEqualTo(StatusEnum.CANCELADO);
        assertThat(gravado.getPagamento().getStatus()).isEqualTo(StatusPagamentoEnum.CANCELADO);
        assertThat(produto.getEstoque()).isEqualTo(10);
    }

    @Test
    void fazerPedido_CartaoComErroNaTokenizacaoDeveCancelarPedidoSemCobrar() {
        // Arrange
        Produto produto = produtoComEstoque(10);
        Pedido pedido = novoPedido(produto, TipoPagamentoEnum.CREDIT_CARD);
        prepararCriacaoDoPedido(pedido);
        when(cartaoService.obterOuTokenizar(any(), any(), any())).thenThrow(
                new br.com.fiap.rei_dos_piratas.domain.exceptions.ApiExternaException("Erro no Asaas"));

        // Act & Assert
        assertThatThrownBy(() -> pedidoService.fazerPedido(pedido, new PagamentoCartao(null, cartaoNovo, 1, "200.1.2.3")))
                .isInstanceOf(br.com.fiap.rei_dos_piratas.domain.exceptions.ApiExternaException.class);
        assertThat(ultimoPedidoGravado().getStatus()).isEqualTo(StatusEnum.CANCELADO);
        assertThat(produto.getEstoque()).isEqualTo(10);
        verify(gatewayPagamento, never()).criarCobranca(any());
    }

    @Test
    void fazerPedido_CartaoRecusadoDeveRegistrarARecusaEmTransacao() {
        // Arrange
        Pedido pedido = novoPedido(produtoComEstoque(10), TipoPagamentoEnum.CREDIT_CARD);
        prepararCriacaoDoPedido(pedido);
        prepararCartaoTokenizado();
        when(gatewayPagamento.criarCobranca(any())).thenThrow(new PagamentoRecusadoException("Transação não autorizada"));
        List<Boolean> registrouDentroDeTransacao = new ArrayList<>();
        when(pedidoRepository.update(any(Pedido.class))).thenAnswer(inv -> {
            registrouDentroDeTransacao.add(executor.dentroDeTransacao);
            return inv.getArgument(0);
        });

        // Act
        assertThatThrownBy(() -> pedidoService.fazerPedido(pedido, new PagamentoCartao(null, cartaoNovo, 1, "200.1.2.3")))
                .isInstanceOf(PagamentoRecusadoException.class);

        // Assert
        assertThat(registrouDentroDeTransacao).isNotEmpty().containsOnly(true);
    }

    // ---- PIX e boleto: mesma sequência do cartão (T1 -> cobra sem transação -> T2) ----

    /** Pedido como relido do banco depois da T1: outra instância, mesmo id. */
    private Pedido relidoDoBanco(TipoPagamentoEnum tipo, StatusEnum status, StatusPagamentoEnum statusPagamento) {
        Pedido relido = pedidoRelidoDoBanco(status, statusPagamento);
        relido.getPagamento().setTipo(tipo);
        return relido;
    }

    @ParameterizedTest
    @org.junit.jupiter.params.provider.EnumSource(value = TipoPagamentoEnum.class, names = {"BOLETO", "PIX"})
    void fazerPedido_PixEBoletoGravamEmTransacaoEFalamComOAsaasForaDela(TipoPagamentoEnum tipo) {
        Pedido pedido = novoPedido(produtoComEstoque(10), tipo);
        prepararCriacaoDoPedido(pedido);
        List<String> passos = new ArrayList<>();
        when(clienteService.obterOuCriarClienteCobranca(any(), any())).thenAnswer(inv -> {
            passos.add("cliente " + executor.dentroDeTransacao);
            return inv.getArgument(0);
        });
        when(pedidoRepository.create(any(Pedido.class))).thenAnswer(inv -> {
            passos.add("grava " + executor.dentroDeTransacao);
            Pedido salvo = inv.getArgument(0);
            salvo.setId(10L);
            return salvo;
        });
        when(gatewayPagamento.criarCobranca(any())).thenAnswer(inv -> {
            passos.add("cobra " + executor.dentroDeTransacao);
            return cobrancaCriada("pay_000001", new BigDecimal("219.20"));
        });
        when(pedidoRepository.update(any(Pedido.class))).thenAnswer(inv -> {
            passos.add("registra " + executor.dentroDeTransacao);
            return inv.getArgument(0);
        });

        pedidoService.fazerPedido(pedido);

        assertThat(passos).containsExactly("cliente false", "grava true", "cobra false", "registra true");
    }

    @Test
    void fazerPedido_CartaoCadastraOClienteNoAsaasForaDeTransacao() {
        Pedido pedido = novoPedido(produtoComEstoque(10), TipoPagamentoEnum.CREDIT_CARD);
        prepararCriacaoDoPedido(pedido);
        prepararCartaoTokenizado();
        List<Boolean> cadastrouEmTransacao = new ArrayList<>();
        when(clienteService.obterOuCriarClienteCobranca(any(), any())).thenAnswer(inv -> {
            cadastrouEmTransacao.add(executor.dentroDeTransacao);
            return inv.getArgument(0);
        });

        pedidoService.fazerPedido(pedido, new PagamentoCartao(null, cartaoNovo, 1, "200.1.2.3"));

        assertThat(cadastrouEmTransacao).containsExactly(false);
    }

    @Test
    void fazerPedido_FalhaNoCadastroDoClienteNoAsaasNaoGravaNemReserva() {
        Produto produto = produtoComEstoque(10);
        Pedido pedido = novoPedido(produto, TipoPagamentoEnum.PIX);
        prepararCriacaoDoPedido(pedido);
        when(clienteService.obterOuCriarClienteCobranca(any(), any())).thenThrow(new ApiExternaException("Erro no Asaas"));

        assertThatThrownBy(() -> pedidoService.fazerPedido(pedido)).isInstanceOf(ApiExternaException.class);

        verify(pedidoRepository, never()).create(any());
        verify(gatewayPagamento, never()).criarCobranca(any());
        assertThat(produto.getEstoque()).isEqualTo(10);
    }

    @Test
    void fazerPedido_BoletoRegistraACobrancaNoPedidoRelidoDoBanco() {
        Pedido pedido = novoPedido(produtoComEstoque(10), TipoPagamentoEnum.BOLETO);
        prepararCriacaoDoPedido(pedido);
        Pedido relido = relidoDoBanco(TipoPagamentoEnum.BOLETO, StatusEnum.AGUARDANDO_PAGAMENTO, StatusPagamentoEnum.PENDENTE);
        when(gatewayPagamento.criarCobranca(any())).thenReturn(cobrancaDeBoleto("pay_boleto", "https://asaas/pay_boleto"));

        Pedido resultado = pedidoService.fazerPedido(pedido);

        assertThat(resultado).isSameAs(relido);
        assertThat(relido.getPagamento().getIdCobranca()).isEqualTo("pay_boleto");
        assertThat(relido.getPagamento().getUrlBoleto()).isEqualTo("https://asaas/pay_boleto");
        assertThat(relido.getPagamento().getDataVencimento()).isEqualTo(LocalDate.now(FUSO_LOJA).plusDays(3));
        assertThat(relido.getPagamento().getValorLiquido()).isEqualByComparingTo("218.20");
        assertThat(relido.getPagamento().getStatus()).isEqualTo(StatusPagamentoEnum.PENDENTE);
    }

    @ParameterizedTest
    @org.junit.jupiter.params.provider.EnumSource(value = StatusPagamentoEnum.class, names = {"CONFIRMADO", "RECEBIDO"})
    void fazerPedido_PixPagoAntesDoRegistroNaoERebaixado(StatusPagamentoEnum statusDoEvento) {
        Pedido pedido = novoPedido(produtoComEstoque(10), TipoPagamentoEnum.PIX);
        prepararCriacaoDoPedido(pedido);
        Pedido relido = relidoDoBanco(TipoPagamentoEnum.PIX, StatusEnum.PREPARANDO_ENVIO, statusDoEvento);
        relido.getPagamento().setIdCobranca("pay_do_evento");

        Pedido resultado = pedidoService.fazerPedido(pedido);

        assertThat(resultado.getStatus()).isEqualTo(StatusEnum.PREPARANDO_ENVIO);
        assertThat(resultado.getPagamento().getStatus()).isEqualTo(statusDoEvento);
        assertThat(resultado.getPagamento().getIdCobranca()).isEqualTo("pay_do_evento");
        assertThat(resultado.getPagamento().getValorLiquido()).isEqualByComparingTo("219.20");
        verify(gatewayPagamento, never()).cancelarCobranca(any());
    }

    @ParameterizedTest
    @org.junit.jupiter.params.provider.EnumSource(value = TipoPagamentoEnum.class, names = {"BOLETO", "PIX"})
    void fazerPedido_ErroDoAsaasCancelaDevolveAsReservasEPropaga(TipoPagamentoEnum tipo) {
        Produto produto = produtoComEstoque(10);
        Pedido pedido = novoPedido(produto, tipo);
        prepararCriacaoDoPedido(pedido);
        when(gatewayPagamento.criarCobranca(any())).thenThrow(new ApiExternaException("Erro no Asaas"));

        assertThatThrownBy(() -> pedidoService.fazerPedido(pedido)).isInstanceOf(ApiExternaException.class);

        Pedido gravado = ultimoPedidoGravado();
        assertThat(gravado.getStatus()).isEqualTo(StatusEnum.CANCELADO);
        assertThat(gravado.getPagamento().getStatus()).isEqualTo(StatusPagamentoEnum.CANCELADO);
        assertThat(produto.getEstoque()).isEqualTo(10);
        verify(cupomPedidoService, times(1)).liberarUso(10L);
        verify(gatewayPagamento, times(1)).criarCobranca(any());
    }

    @Test
    void fazerPedido_PixRecusadoCancelaDevolveAsReservasEPropaga() {
        Produto produto = produtoComEstoque(10);
        Pedido pedido = novoPedido(produto, TipoPagamentoEnum.PIX);
        prepararCriacaoDoPedido(pedido);
        when(gatewayPagamento.criarCobranca(any())).thenThrow(new PagamentoRecusadoException("recusado"));

        assertThatThrownBy(() -> pedidoService.fazerPedido(pedido)).isInstanceOf(PagamentoRecusadoException.class);

        assertThat(ultimoPedidoGravado().getStatus()).isEqualTo(StatusEnum.CANCELADO);
        assertThat(produto.getEstoque()).isEqualTo(10);
        verify(cupomPedidoService, times(1)).liberarUso(10L);
    }

    @ParameterizedTest
    @org.junit.jupiter.params.provider.EnumSource(value = TipoPagamentoEnum.class, names = {"BOLETO", "PIX"})
    void fazerPedido_AsaasSemRespostaMantemPendenteSemRepetirACobranca(TipoPagamentoEnum tipo) {
        Produto produto = produtoComEstoque(10);
        Pedido pedido = novoPedido(produto, tipo);
        prepararCriacaoDoPedido(pedido);
        when(gatewayPagamento.criarCobranca(any())).thenThrow(
                new br.com.fiap.rei_dos_piratas.domain.exceptions.CobrancaSemRespostaException("sem resposta"));

        Pedido resultado = pedidoService.fazerPedido(pedido);

        assertThat(resultado.getStatus()).isEqualTo(StatusEnum.AGUARDANDO_PAGAMENTO);
        assertThat(resultado.getPagamento().getStatus()).isEqualTo(StatusPagamentoEnum.PENDENTE);
        assertThat(resultado.getPagamento().getIdCobranca()).isNull();
        // O boleto pode existir no Asaas com este vencimento
        assertThat(resultado.getPagamento().getDataVencimento())
                .isEqualTo(tipo == TipoPagamentoEnum.BOLETO ? LocalDate.now(FUSO_LOJA).plusDays(3) : null);
        assertThat(produto.getEstoque()).isEqualTo(8);
        verify(cupomPedidoService, never()).liberarUso(any());
        verify(gatewayPagamento, times(1)).criarCobranca(any());
    }

    @Test
    void fazerPedido_CanceladoPeloClienteDuranteACobrancaCancelaACobrancaNoAsaasForaDeTransacao() {
        Pedido pedido = novoPedido(produtoComEstoque(10), TipoPagamentoEnum.PIX);
        prepararCriacaoDoPedido(pedido);
        Pedido relido = relidoDoBanco(TipoPagamentoEnum.PIX, StatusEnum.CANCELADO, StatusPagamentoEnum.CANCELADO);
        List<Boolean> cancelouEmTransacao = new ArrayList<>();
        doAnswer(inv -> {
            cancelouEmTransacao.add(executor.dentroDeTransacao);
            return null;
        }).when(gatewayPagamento).cancelarCobranca("pay_000001");

        Pedido resultado = pedidoService.fazerPedido(pedido);

        assertThat(cancelouEmTransacao).containsExactly(false);
        assertThat(resultado).isSameAs(relido);
        assertThat(relido.getStatus()).isEqualTo(StatusEnum.CANCELADO);
        assertThat(relido.getPagamento().getStatus()).isEqualTo(StatusPagamentoEnum.CANCELADO);
        assertThat(relido.getPagamento().getIdCobranca()).isEqualTo("pay_000001");
    }

    @Test
    void fazerPedido_FalhaAoCancelarACobrancaDoPedidoCanceladoNaoSobe() {
        Pedido pedido = novoPedido(produtoComEstoque(10), TipoPagamentoEnum.PIX);
        prepararCriacaoDoPedido(pedido);
        relidoDoBanco(TipoPagamentoEnum.PIX, StatusEnum.CANCELADO, StatusPagamentoEnum.CANCELADO);
        doThrow(new ApiExternaException("erro")).when(gatewayPagamento).cancelarCobranca(any());

        assertThat(pedidoService.fazerPedido(pedido).getStatus()).isEqualTo(StatusEnum.CANCELADO);
        verify(gatewayPagamento).cancelarCobranca("pay_000001");
    }

    @Test
    void fazerPedido_CartaoPeloMetodoSemCartaoERecusadoAntesDeGravar() {
        Pedido pedido = novoPedido(produtoComEstoque(10), TipoPagamentoEnum.CREDIT_CARD);
        prepararCriacaoDoPedido(pedido);

        assertThatThrownBy(() -> pedidoService.fazerPedido(pedido)).isInstanceOf(RegraDeNegocioException.class);

        verify(pedidoRepository, never()).create(any());
    }

    @Test
    void fazerPedido_PixPeloMetodoDoCartaoTambemCobraForaDeTransacao() {
        // Arrange
        Pedido pedido = novoPedido(produtoComEstoque(10), TipoPagamentoEnum.PIX);
        prepararCriacaoDoPedido(pedido);
        List<Boolean> cobrouDentroDeTransacao = new ArrayList<>();
        when(gatewayPagamento.criarCobranca(any())).thenAnswer(inv -> {
            cobrouDentroDeTransacao.add(executor.dentroDeTransacao);
            return cobrancaCriada("pay_000001", new BigDecimal("219.20"));
        });

        // Act
        pedidoService.fazerPedido(pedido, null);

        // Assert
        assertThat(cobrouDentroDeTransacao).containsExactly(false);
    }

    // ---- Cobrança sem resposta: o evento completa o id da cobrança ----

    @Test
    void processarEventoCobranca_ConfirmacaoDeCobrancaSemIdDevePreencherComOIdDoEventoELiberarEnvio() {
        // Arrange: o Asaas não respondeu na criação, então o pagamento ficou sem id da cobrança
        Pedido pedido = pedidoDeCartaoAguardandoPagamento(1L, 10, 2);
        pedido.getPagamento().setIdCobranca(null);
        when(pedidoRepository.findById(1L)).thenReturn(pedido);
        prepararCriacaoDeFrete();

        // Act
        pedidoService.processarEventoCobranca(1L, new EventoPagamento("evt_1", TipoEventoPagamento.CONFIRMADA,
                "PAYMENT_CONFIRMED", LocalDateTime.now(), "pay_do_evento", 1L, null));

        // Assert
        assertThat(pedido.getPagamento().getIdCobranca()).isEqualTo("pay_do_evento");
        assertThat(pedido.getPagamento().getStatus()).isEqualTo(StatusPagamentoEnum.CONFIRMADO);
        assertThat(pedido.getStatus()).isEqualTo(StatusEnum.PREPARANDO_ENVIO);
    }

    @Test
    void processarEventoCobranca_ConfirmacaoNaoDeveSobrescreverOIdDaCobrancaJaGravado() {
        // Arrange
        Pedido pedido = pedidoDeCartaoAguardandoPagamento(1L, 10, 2);
        when(pedidoRepository.findById(1L)).thenReturn(pedido);
        prepararCriacaoDeFrete();

        // Act
        pedidoService.processarEventoCobranca(1L, new EventoPagamento("evt_1", TipoEventoPagamento.CONFIRMADA,
                "PAYMENT_CONFIRMED", LocalDateTime.now(), "pay_outro", 1L, null));

        // Assert
        assertThat(pedido.getPagamento().getIdCobranca()).isEqualTo("pay_000001");
    }

    // ---- Escolha do serviço de frete ----

    @Test
    void fazerPedido_ServicoDeFreteQueNaoEhOPrimeiroDaListaDeveSerAceitoComOPrecoDele() {
        // Arrange: bug — só a primeira opção retornada pelo Melhor Envio era considerada
        Pedido pedido = novoPedido(produtoComEstoque(10), TipoPagamentoEnum.PIX);
        pedido.setServicoEntrega(2L);
        prepararCriacaoDoPedido(pedido);
        Transportadora correios = new Transportadora(1L, "Correios", "https://example.com/correios.png");
        when(freteService.calcularFreteProdutos(anyString(), any())).thenReturn(List.of(
                new OpcaoFrete(1L, "PAC", BigDecimal.valueOf(21.19), BigDecimal.valueOf(21.19), BigDecimal.ZERO, "R$", 6, correios),
                new OpcaoFrete(2L, "SEDEX", BigDecimal.valueOf(35.50), BigDecimal.valueOf(35.50), BigDecimal.ZERO, "R$", 2, correios)));

        // Act
        Pedido resultado = pedidoService.fazerPedido(pedido);

        // Assert
        assertThat(resultado.getValorFrete()).isEqualByComparingTo("35.50");
        assertThat(resultado.getValorTotal()).isEqualByComparingTo("235.50");
    }

    @Test
    void fazerPedido_ServicoDeFreteForaDaListaDeveLancarNaoEncontradoSemGravar() {
        // Arrange
        Pedido pedido = novoPedido(produtoComEstoque(10), TipoPagamentoEnum.PIX);
        pedido.setServicoEntrega(99L);
        prepararCriacaoDoPedido(pedido);

        // Act & Assert
        assertThatThrownBy(() -> pedidoService.fazerPedido(pedido)).isInstanceOf(ResourceNotFoundException.class);
        verify(pedidoRepository, never()).create(any());
    }

    // ---- Envio do pedido (caracterizado antes da migração para GatewayFrete) ----

    private Pedido pedidoComFrete(Long id, StatusEnum status, UUID pedidoFrete) {
        Pedido pedido = pedidoDeCartaoAguardandoPagamento(id, 10, 2);
        pedido.setStatus(status);
        pedido.setPedidoFrete(pedidoFrete);
        pedido.setNotaFiscal(notaAutorizada(id));
        return pedido;
    }

    private static final String CHAVE_NFE = "35261145920661000173550010000001231000001234";

    private br.com.fiap.rei_dos_piratas.domain.entity.fiscal.NotaFiscal notaAutorizada(Long pedidoId) {
        br.com.fiap.rei_dos_piratas.domain.entity.fiscal.NotaFiscal nota =
                br.com.fiap.rei_dos_piratas.domain.entity.fiscal.NotaFiscal.venda(pedidoId);
        nota.setIdDocumento("nf_" + pedidoId);
        nota.aplicarSituacao(new br.com.fiap.rei_dos_piratas.domain.gateway.SituacaoNotaFiscal("nf_" + pedidoId,
                br.com.fiap.rei_dos_piratas.domain.Enum.StatusNotaFiscalEnum.AUTORIZADA, 123, 1, CHAVE_NFE, "1352600", null, null));
        return nota;
    }

    /** Pedido pago, com nota autorizada e ainda sem envio no Melhor Envio. */
    private Pedido pedidoProntoParaOrganizar(Long id) {
        Pedido pedido = pedidoDeCartaoAguardandoPagamento(id, 10, 2);
        pedido.setStatus(StatusEnum.PREPARANDO_ENVIO);
        pedido.setNotaFiscal(notaAutorizada(id));
        when(pedidoRepository.findByIdsAndStatus(List.of(id), StatusEnum.PREPARANDO_ENVIO)).thenReturn(List.of(pedido));
        when(pedidoRepository.findById(id)).thenReturn(pedido);
        return pedido;
    }

    @Test
    void pagamentoConfirmado_NaoCriaOEnvioNoMelhorEnvio() {
        // o envio comercial exige a chave da NF-e, que ainda não existe no pagamento
        Pedido pedido = pedidoDeCartaoAguardandoPagamento(1L, 10, 2);
        when(pedidoRepository.findById(1L)).thenReturn(pedido);
        prepararCriacaoDeFrete();

        pedidoService.processarEventoCobranca(1L, eventoCobranca(TipoEventoPagamento.CONFIRMADA, 1L));

        assertThat(pedido.getStatus()).isEqualTo(StatusEnum.PREPARANDO_ENVIO);
        assertThat(pedido.getPedidoFrete()).isNull();
        verify(gatewayFrete, never()).criarEnvio(any());
    }

    @Test
    void organizarPedidosParaEnvio_DeveEnviarLojaComoRemetenteClienteComoDestinoProdutosVolumeEChaveDaNota() {
        // Arrange
        pedidoProntoParaOrganizar(1L);
        prepararCriacaoDeFrete();
        when(gatewayFrete.comprarEnvios(any())).thenReturn(new ResultadoCompraEnvios(null));

        // Act
        pedidoService.organizarPedidosParaEnvio(List.of(1L));

        // Assert
        ArgumentCaptor<SolicitacaoEnvio> captor = ArgumentCaptor.forClass(SolicitacaoEnvio.class);
        verify(gatewayFrete).criarEnvio(captor.capture());
        SolicitacaoEnvio envio = captor.getValue();
        assertThat(envio.servico()).isEqualTo(1L);
        assertThat(envio.remetente().nome()).isEqualTo("Rei dos Piratas");
        assertThat(envio.remetente().cnpj()).isEqualTo("12345678901234");
        assertThat(envio.remetente().cep()).isEqualTo("12345678");
        assertThat(envio.remetente().uf()).isEqualTo("SP");
        assertThat(envio.destinatario().nome()).isEqualTo("João Silva");
        assertThat(envio.destinatario().cpf()).isEqualTo("52998224725");
        assertThat(envio.destinatario().email()).isEqualTo("joao@gmail.com");
        assertThat(envio.produtos()).singleElement().satisfies(produto -> {
            assertThat(produto.nome()).isEqualTo("Produto Teste");
            assertThat(produto.quantidade()).isEqualTo(2);
            assertThat(produto.valorUnitario()).isEqualByComparingTo("100");
        });
        // menos de 6 itens: altura = profundidade (0,2 -> 0) x 2 + 3; caixa 16 x 26; peso 0,3 x 2
        assertThat(envio.volume().altura()).isEqualTo(3);
        assertThat(envio.volume().largura()).isEqualTo(16);
        assertThat(envio.volume().comprimento()).isEqualTo(26);
        assertThat(envio.volume().peso()).isEqualByComparingTo("0.6");
        assertThat(envio.valorSeguro()).isEqualByComparingTo("221.19");
        assertThat(envio.lembrete()).isEqualTo("Entrega do pedido 1");
        assertThat(envio.chaveNotaFiscal()).isEqualTo(CHAVE_NFE);
    }

    @Test
    void organizarPedidosParaEnvio_PedidoSemEnvioGravaOEnvioCriadoECompraEle() {
        // Arrange
        Pedido pedido = pedidoProntoParaOrganizar(1L);
        prepararCriacaoDeFrete();
        UUID frete = UUID.randomUUID();
        when(gatewayFrete.criarEnvio(any())).thenReturn(new EnvioCriado(frete, "ORD-1", new BigDecimal("21.19"), 6));
        when(gatewayFrete.comprarEnvios(List.of(frete))).thenReturn(new ResultadoCompraEnvios(null));

        // Act
        String mensagem = pedidoService.organizarPedidosParaEnvio(List.of(1L));

        // Assert
        assertThat(mensagem).isNull();
        assertThat(pedido.getPedidoFrete()).isEqualTo(frete);
        assertThat(pedido.getProtocoloEnvio()).isEqualTo("ORD-1");
        assertThat(pedido.getDataPrevisaoEntrega()).isNotNull();
        verify(pedidoRepository).updateStatusBatch(List.of(1L), StatusEnum.AGUARDANDO_GERACAO_ETIQUETA);
    }

    @Test
    void organizarPedidosParaEnvio_ChamadasAoMelhorEnvioFicamForaDaTransacao() {
        // Arrange
        pedidoProntoParaOrganizar(1L);
        prepararCriacaoDeFrete();
        boolean[] dentro = {false};
        when(gatewayFrete.criarEnvio(any())).thenAnswer(inv -> {
            dentro[0] |= executor.dentroDeTransacao;
            return new EnvioCriado(UUID.randomUUID(), "ORD-1", new BigDecimal("21.19"), 6);
        });
        when(gatewayFrete.comprarEnvios(any())).thenAnswer(inv -> {
            dentro[0] |= executor.dentroDeTransacao;
            return new ResultadoCompraEnvios(null);
        });

        // Act
        pedidoService.organizarPedidosParaEnvio(List.of(1L));

        // Assert
        assertThat(dentro[0]).isFalse();
    }

    @Test
    void organizarPedidosParaEnvio_PedidoSemNotaAutorizadaNaoCriaEnvioNemCompra() {
        // Arrange
        Pedido pedido = pedidoProntoParaOrganizar(1L);
        pedido.setNotaFiscal(br.com.fiap.rei_dos_piratas.domain.entity.fiscal.NotaFiscal.venda(1L));

        // Act & Assert
        assertThatThrownBy(() -> pedidoService.organizarPedidosParaEnvio(List.of(1L)))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("1");
        verify(gatewayFrete, never()).criarEnvio(any());
        verify(gatewayFrete, never()).comprarEnvios(any());
    }

    @Test
    void organizarPedidosParaEnvio_PedidoComEnvioJaCriadoNaoCriaOutro() {
        // Arrange
        UUID frete = UUID.randomUUID();
        when(pedidoRepository.findByIdsAndStatus(List.of(1L), StatusEnum.PREPARANDO_ENVIO))
                .thenReturn(List.of(pedidoComFrete(1L, StatusEnum.PREPARANDO_ENVIO, frete)));
        when(gatewayFrete.comprarEnvios(List.of(frete))).thenReturn(new ResultadoCompraEnvios(null));

        // Act
        pedidoService.organizarPedidosParaEnvio(List.of(1L));

        // Assert
        verify(gatewayFrete, never()).criarEnvio(any());
        verify(gatewayFrete).comprarEnvios(List.of(frete));
    }

    @Test
    void organizarPedidosParaEnvio_CompraAprovadaDeveMoverParaAguardandoGeracaoDeEtiqueta() {
        // Arrange
        UUID frete = UUID.randomUUID();
        when(pedidoRepository.findByIdsAndStatus(List.of(1L), StatusEnum.PREPARANDO_ENVIO))
                .thenReturn(List.of(pedidoComFrete(1L, StatusEnum.PREPARANDO_ENVIO, frete)));
        when(gatewayFrete.comprarEnvios(List.of(frete))).thenReturn(new ResultadoCompraEnvios(null));

        // Act
        String mensagem = pedidoService.organizarPedidosParaEnvio(List.of(1L));

        // Assert
        assertThat(mensagem).isNull();
        verify(pedidoRepository).updateStatusBatch(List.of(1L), StatusEnum.AGUARDANDO_GERACAO_ETIQUETA);
    }

    @Test
    void organizarPedidosParaEnvio_CompraComMensagemDeErroDeveRetornarAMensagemSemMudarStatus() {
        // Arrange
        UUID frete = UUID.randomUUID();
        when(pedidoRepository.findByIdsAndStatus(List.of(1L), StatusEnum.PREPARANDO_ENVIO))
                .thenReturn(List.of(pedidoComFrete(1L, StatusEnum.PREPARANDO_ENVIO, frete)));
        when(gatewayFrete.comprarEnvios(any())).thenReturn(new ResultadoCompraEnvios("Saldo insuficiente"));

        // Act
        String mensagem = pedidoService.organizarPedidosParaEnvio(List.of(1L));

        // Assert
        assertThat(mensagem).isEqualTo("Saldo insuficiente");
        verify(pedidoRepository, never()).updateStatusBatch(any(), any());
    }

    @Test
    void gerarEtiquetasParaEnvio_DeveInformarOResultadoPorPedidoEAvancarSoOsGerados() {
        // Arrange
        UUID frete1 = UUID.randomUUID();
        UUID frete2 = UUID.randomUUID();
        when(pedidoRepository.findByIdsAndStatus(List.of(1L, 2L), StatusEnum.AGUARDANDO_GERACAO_ETIQUETA)).thenReturn(List.of(
                pedidoComFrete(1L, StatusEnum.AGUARDANDO_GERACAO_ETIQUETA, frete1),
                pedidoComFrete(2L, StatusEnum.AGUARDANDO_GERACAO_ETIQUETA, frete2)));
        when(gatewayFrete.gerarEtiquetas(any())).thenReturn(Map.of(
                frete1, new ResultadoEtiqueta(true, "OK"),
                frete2, new ResultadoEtiqueta(false, "Sem saldo")));

        // Act
        Map<Long, String> resultado = pedidoService.gerarEtiquetasParaEnvio(List.of(1L, 2L));

        // Assert
        assertThat(resultado).containsEntry(1L, "Etiqueta gerada com sucesso")
                .containsEntry(2L, "Erro ao gerar etiqueta: Sem saldo");
        verify(pedidoRepository).updateStatusBatch(List.of(1L), StatusEnum.AGUARDANDO_POSTAGEM);
    }

    @Test
    void imprimirEtiquetasEnvio_DeveRetornarOLinkDoFornecedor() {
        // Arrange
        UUID frete = UUID.randomUUID();
        when(pedidoRepository.findByIdsAndStatus(List.of(1L), StatusEnum.AGUARDANDO_POSTAGEM))
                .thenReturn(List.of(pedidoComFrete(1L, StatusEnum.AGUARDANDO_POSTAGEM, frete)));
        when(gatewayFrete.obterLinkImpressao(List.of(frete))).thenReturn("https://example.com/etiquetas.pdf");

        // Act & Assert
        assertThat(pedidoService.imprimirEtiquetasEnvio(List.of(1L))).isEqualTo("https://example.com/etiquetas.pdf");
    }

    // ---- Cancelamento: cobrança pendente é cancelada no fornecedor; pagamento feito é estornado ----

    private Pedido pedidoParaCancelar(StatusEnum status, StatusPagamentoEnum statusPagamento, String idCobranca) {
        Pedido pedido = pedidoDeCartaoAguardandoPagamento(1L, 8, 2);
        pedido.setStatus(status);
        pedido.getPagamento().setTipo(TipoPagamentoEnum.PIX);
        pedido.getPagamento().setStatus(statusPagamento);
        pedido.getPagamento().setIdCobranca(idCobranca);
        pedido.getPagamento().setValor(new BigDecimal("221.19"));
        when(pedidoRepository.findById(1L)).thenReturn(pedido);
        when(pedidoRepository.update(any(Pedido.class))).thenAnswer(invocation -> invocation.getArgument(0));
        return pedido;
    }

    @Test
    void cancelarPedido_PendenteDeveCancelarACobrancaForaDeTransacaoEMarcarPagamentoCancelado() {
        // Arrange
        Pedido pedido = pedidoParaCancelar(StatusEnum.AGUARDANDO_PAGAMENTO, StatusPagamentoEnum.PENDENTE, "pay_p");
        List<Boolean> cancelouEmTransacao = new ArrayList<>();
        doAnswer(inv -> {
            cancelouEmTransacao.add(executor.dentroDeTransacao);
            return null;
        }).when(gatewayPagamento).cancelarCobranca("pay_p");

        // Act
        Pedido resultado = pedidoService.cancelarPedido(1L);

        // Assert
        assertThat(cancelouEmTransacao).containsExactly(false);
        assertThat(resultado.getStatus()).isEqualTo(StatusEnum.CANCELADO);
        assertThat(pedido.getPagamento().getStatus()).isEqualTo(StatusPagamentoEnum.CANCELADO);
        assertThat(pedido.getProdutosAdicionados().getFirst().getProduto().getEstoque()).isEqualTo(10);
        verifyNoInteractions(estornoPagamentoService);
    }

    @Test
    void cancelarPedido_PendenteComFalhaAoCancelarACobrancaDeveCancelarOPedidoMesmoAssim() {
        // Arrange: se o cliente pagar depois, o pagamento tardio é estornado
        Pedido pedido = pedidoParaCancelar(StatusEnum.AGUARDANDO_PAGAMENTO, StatusPagamentoEnum.PENDENTE, "pay_p");
        doThrow(new br.com.fiap.rei_dos_piratas.domain.exceptions.ApiExternaException("Asaas fora"))
                .when(gatewayPagamento).cancelarCobranca(any());

        // Act
        Pedido resultado = pedidoService.cancelarPedido(1L);

        // Assert
        assertThat(resultado.getStatus()).isEqualTo(StatusEnum.CANCELADO);
        assertThat(pedido.getPagamento().getStatus()).isEqualTo(StatusPagamentoEnum.CANCELADO);
    }

    @Test
    void cancelarPedido_PendenteSemCobrancaNaoDeveChamarOFornecedor() {
        // Arrange
        pedidoParaCancelar(StatusEnum.AGUARDANDO_PAGAMENTO, StatusPagamentoEnum.PENDENTE, null);

        // Act
        pedidoService.cancelarPedido(1L);

        // Assert
        verify(gatewayPagamento, never()).cancelarCobranca(any());
    }

    @Test
    void cancelarPedido_PagoDeveEstornarOValorTotalComFreteDevolvendoOEstoque() {
        // Arrange
        Pedido pedido = pedidoParaCancelar(StatusEnum.PREPARANDO_ENVIO, StatusPagamentoEnum.RECEBIDO, "pay_r");
        when(estornoPagamentoService.estornar(eq(1L), any(), any())).thenAnswer(inv -> {
            java.util.function.Function<Pedido, Estorno> registrar = inv.getArgument(1);
            registrar.apply(pedido);
            return pedido;
        });

        // Act
        Pedido resultado = pedidoService.cancelarPedido(1L);

        // Assert
        verify(estornoPagamentoService).estornar(eq(1L), any(), eq("Cancelamento do pedido 1"));
        assertThat(resultado.getStatus()).isEqualTo(StatusEnum.CANCELADO);
        assertThat(pedido.getProdutosAdicionados().getFirst().getProduto().getEstoque()).isEqualTo(10);
        assertThat(pedido.getPagamento().getEstornos()).singleElement().satisfies(estorno -> {
            assertThat(estorno.getOrigem()).isEqualTo(OrigemEstornoEnum.CANCELAMENTO);
            assertThat(estorno.getValor()).isEqualByComparingTo("221.19");
        });
        verify(gatewayPagamento, never()).cancelarCobranca(any());
    }

    @Test
    void cancelarPedido_CartaoAprovadoAindaAguardandoPagamentoDeveSerEstornado() {
        // Arrange: cartão aprovado na criação; o pedido só sai de AGUARDANDO_PAGAMENTO com o evento
        Pedido pedido = pedidoParaCancelar(StatusEnum.AGUARDANDO_PAGAMENTO, StatusPagamentoEnum.CONFIRMADO, "pay_c");
        when(estornoPagamentoService.estornar(eq(1L), any(), any())).thenReturn(pedido);

        // Act
        pedidoService.cancelarPedido(1L);

        // Assert
        verify(estornoPagamentoService).estornar(eq(1L), any(), any());
        verify(gatewayPagamento, never()).cancelarCobranca(any());
    }

    // ---- Consulta dos estornos do pedido ----

    @Test
    void listarEstornos_DeveRetornarOsEstornosDoPagamentoDoPedido() {
        // Arrange
        Pedido pedido = pedidoAguardandoPagamento(TipoPagamentoEnum.PIX, 10);
        pedido.getPagamento().setValor(new BigDecimal("221.19"));
        pedido.getPagamento().setStatus(StatusPagamentoEnum.RECEBIDO);
        Estorno estorno = pedido.getPagamento().solicitarEstorno(OrigemEstornoEnum.CANCELAMENTO, null, new BigDecimal("221.19"));
        when(pedidoRepository.findById(1L)).thenReturn(pedido);

        // Act & Assert
        assertThat(pedidoService.listarEstornos(1L)).containsExactly(estorno);
    }

    @Test
    void listarEstornos_PedidoSemPagamentoDeveRetornarListaVazia() {
        // Arrange
        Pedido pedido = pedidoDoCliente(1L, criarCliente());
        pedido.setPagamento(null);
        when(pedidoRepository.findById(1L)).thenReturn(pedido);

        // Act & Assert
        assertThat(pedidoService.listarEstornos(1L)).isEmpty();
    }

    @Test
    void listarEstornos_PedidoDeOutroClienteDeveLancarNaoEncontrado() {
        // Arrange: os estornos são dados do pedido; só o dono ou funcionário vê
        autenticarComo(TipoConta.CLIENTE, 99L);
        when(pedidoRepository.findById(1L)).thenReturn(pedidoDoCliente(1L, criarCliente()));

        // Act & Assert
        assertThatThrownBy(() -> pedidoService.listarEstornos(1L)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void fazerPedido_RecusaItemDesativadoSemBaixarEstoque() {
        // Arrange
        Cliente cliente = criarCliente();
        Produto ativo = criarProduto(1L, "Produto Ainda Ativo", "Jonas Oliveira", "ACAO", 10, BigDecimal.valueOf(100));
        Produto desativado = criarProduto(2L, "Produto Fora de Linha", "Jonas Oliveira", "ACAO", 10, BigDecimal.valueOf(100));
        desativado.desativar();
        List<ItemProdutoPedido> itens = new ArrayList<>(List.of(new ItemProdutoPedido(ativo, 1), new ItemProdutoPedido(desativado, 1)));
        Pedido pedido = new Pedido(null, LocalDate.now(), null, null, null, BigDecimal.valueOf(200), BigDecimal.valueOf(0),
                StatusEnum.AGUARDANDO_PAGAMENTO, cliente, itens, criarEndereco(cliente), 1L, null, null, null, null, null, null);
        when(freteService.calcularFreteProdutos(anyString(), any())).thenReturn(criarListaFretes(1L));

        // Act & Assert
        assertThatThrownBy(() -> pedidoService.fazerPedido(pedido))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("Produto Fora de Linha");
        verify(produtoRepository, never()).ajustarEstoque(any(), anyInt());
        verify(pedidoRepository, never()).create(any(Pedido.class));
        assertThat(ativo.getEstoque()).isEqualTo(10);
    }

    @Test
    void pagamentoConfirmado_DeveSolicitarANotaFiscalDeVenda() {
        Pedido pedido = pedidoDeCartaoAguardandoPagamento(1L, 10, 2);
        when(pedidoRepository.findById(1L)).thenReturn(pedido);
        prepararCriacaoDeFrete();

        pedidoService.processarEventoCobranca(1L, eventoCobranca(TipoEventoPagamento.CONFIRMADA, 1L));

        assertThat(pedido.getNotaFiscal()).isNotNull();
        assertThat(pedido.getNotaFiscal().getStatus()).isEqualTo(br.com.fiap.rei_dos_piratas.domain.Enum.StatusNotaFiscalEnum.SOLICITADA);
        assertThat(pedido.getNotaFiscal().getChaveIdempotencia()).isEqualTo("nfe-pedido-1");
    }

    @Test
    void pagamentoConfirmado_NaoTrocaANotaFiscalJaExistente() {
        Pedido pedido = pedidoDeCartaoAguardandoPagamento(1L, 10, 2);
        br.com.fiap.rei_dos_piratas.domain.entity.fiscal.NotaFiscal existente =
                br.com.fiap.rei_dos_piratas.domain.entity.fiscal.NotaFiscal.venda(1L);
        existente.setId(30L);
        pedido.setNotaFiscal(existente);
        when(pedidoRepository.findById(1L)).thenReturn(pedido);
        prepararCriacaoDeFrete();

        pedidoService.processarEventoCobranca(1L, eventoCobranca(TipoEventoPagamento.CONFIRMADA, 1L));

        assertThat(pedido.getNotaFiscal()).isSameAs(existente);
    }

    @Test
    void processarEventoCobranca_PagamentoConfirmadoEmiteANotaDepoisDaTransacao() {
        Pedido pedido = pedidoDeCartaoAguardandoPagamento(1L, 10, 2);
        when(pedidoRepository.findById(1L)).thenReturn(pedido);
        prepararCriacaoDeFrete();
        boolean[] emitidaDentroDaTransacao = {true};
        doAnswer(inv -> {
            emitidaDentroDaTransacao[0] = executor.dentroDeTransacao;
            return null;
        }).when(emissaoNotaFiscalService).emitirNotaDeVenda(1L);

        pedidoService.processarEventoCobranca(1L, eventoCobranca(TipoEventoPagamento.CONFIRMADA, 1L));

        verify(emissaoNotaFiscalService).emitirNotaDeVenda(1L);
        assertThat(emitidaDentroDaTransacao[0]).isFalse();
    }

    @Test
    void processarEventoCobranca_EmissorSemRespostaNaoDesfazOPagamento() {
        Pedido pedido = pedidoDeCartaoAguardandoPagamento(1L, 10, 2);
        when(pedidoRepository.findById(1L)).thenReturn(pedido);
        prepararCriacaoDeFrete();
        doThrow(new br.com.fiap.rei_dos_piratas.domain.exceptions.NotaFiscalSemRespostaException("sem resposta"))
                .when(emissaoNotaFiscalService).emitirNotaDeVenda(1L);

        assertThatCode(() -> pedidoService.processarEventoCobranca(1L, eventoCobranca(TipoEventoPagamento.CONFIRMADA, 1L)))
                .doesNotThrowAnyException();
        assertThat(pedido.getStatus()).isEqualTo(StatusEnum.PREPARANDO_ENVIO);
    }

    @Test
    void processarEventoCobranca_NotaRecusadaPeloEmissorNaoDesfazOPagamento() {
        Pedido pedido = pedidoDeCartaoAguardandoPagamento(1L, 10, 2);
        when(pedidoRepository.findById(1L)).thenReturn(pedido);
        prepararCriacaoDeFrete();
        doThrow(new br.com.fiap.rei_dos_piratas.domain.exceptions.NotaFiscalInvalidaException("NCM inválido", "INVALID_NCM", "items[0].ncm"))
                .when(emissaoNotaFiscalService).emitirNotaDeVenda(1L);

        assertThatCode(() -> pedidoService.processarEventoCobranca(1L, eventoCobranca(TipoEventoPagamento.CONFIRMADA, 1L)))
                .doesNotThrowAnyException();
        assertThat(pedido.getStatus()).isEqualTo(StatusEnum.PREPARANDO_ENVIO);
    }

    @Test
    void processarEventoCobranca_CobrancaVencidaNaoEmiteNota() {
        Pedido pedido = pedidoDeCartaoAguardandoPagamento(1L, 10, 2);
        when(pedidoRepository.findById(1L)).thenReturn(pedido);
        when(pedidoRepository.update(any(Pedido.class))).thenAnswer(invocation -> invocation.getArgument(0));

        pedidoService.processarEventoCobranca(1L, eventoCobranca(TipoEventoPagamento.VENCIDA, 1L));

        verify(emissaoNotaFiscalService, never()).emitirNotaDeVenda(any());
    }

    // ---- Nota fiscal no cancelamento do pedido ----

    /** Pedido pago e ainda não enviado, com a nota de venda no status informado. */
    private Pedido pedidoPagoComNota(br.com.fiap.rei_dos_piratas.domain.entity.fiscal.NotaFiscal nota) {
        Pedido pedido = pedidoParaCancelar(StatusEnum.PREPARANDO_ENVIO, StatusPagamentoEnum.CONFIRMADO, "pay_n");
        pedido.setNotaFiscal(nota);
        when(estornoPagamentoService.estornar(eq(1L), any(), any())).thenAnswer(inv -> {
            java.util.function.Function<Pedido, Estorno> registrar = inv.getArgument(1);
            registrar.apply(pedido);
            return pedido;
        });
        return pedido;
    }

    @Test
    void cancelarPedido_PagoComNotaAutorizadaCancelaANotaForaDaTransacao() {
        pedidoPagoComNota(notaAutorizada(1L));
        boolean[] dentroDaTransacao = {true};
        doAnswer(inv -> {
            dentroDaTransacao[0] = executor.dentroDeTransacao;
            return null;
        }).when(notaFiscalService).cancelarNotaDeVenda(eq(1L), anyString());

        pedidoService.cancelarPedido(1L);

        verify(notaFiscalService).cancelarNotaDeVenda(eq(1L), anyString());
        assertThat(dentroDaTransacao[0]).isFalse();
    }

    @Test
    void cancelarPedido_JustificativaDoCancelamentoDaNotaTemOMinimoDaSefaz() {
        pedidoPagoComNota(notaAutorizada(1L));

        pedidoService.cancelarPedido(1L);

        ArgumentCaptor<String> justificativa = ArgumentCaptor.forClass(String.class);
        verify(notaFiscalService).cancelarNotaDeVenda(eq(1L), justificativa.capture());
        assertThat(justificativa.getValue()).hasSizeGreaterThanOrEqualTo(15);
    }

    @Test
    void cancelarPedido_RecusaDoCancelamentoDaNotaNaoImpedeOCancelamentoDoPedido() {
        pedidoPagoComNota(notaAutorizada(1L));
        doThrow(new RegraDeNegocioException("Prazo de cancelamento expirado"))
                .when(notaFiscalService).cancelarNotaDeVenda(eq(1L), anyString());

        Pedido resultado = pedidoService.cancelarPedido(1L);

        assertThat(resultado.getStatus()).isEqualTo(StatusEnum.CANCELADO);
    }

    @Test
    void cancelarPedido_EmissorSemRespostaNaoImpedeOCancelamentoDoPedido() {
        pedidoPagoComNota(notaAutorizada(1L));
        doThrow(new br.com.fiap.rei_dos_piratas.domain.exceptions.NotaFiscalSemRespostaException("sem resposta"))
                .when(notaFiscalService).cancelarNotaDeVenda(eq(1L), anyString());

        Pedido resultado = pedidoService.cancelarPedido(1L);

        assertThat(resultado.getStatus()).isEqualTo(StatusEnum.CANCELADO);
    }

    @Test
    void cancelarPedido_NotaAindaNaoAutorizadaNaoECanceladaAgora() {
        // em processamento: a consulta cancela a nota quando a autorização chegar
        br.com.fiap.rei_dos_piratas.domain.entity.fiscal.NotaFiscal emProcessamento =
                br.com.fiap.rei_dos_piratas.domain.entity.fiscal.NotaFiscal.venda(1L);
        emProcessamento.setIdDocumento("nf_1");
        emProcessamento.setStatus(br.com.fiap.rei_dos_piratas.domain.Enum.StatusNotaFiscalEnum.PROCESSANDO);
        pedidoPagoComNota(emProcessamento);

        pedidoService.cancelarPedido(1L);

        verify(notaFiscalService, never()).cancelarNotaDeVenda(any(), any());
    }

    // ---- E-mail de confirmação do pedido (pagamento confirmado) ----

    private SolicitacaoEmail emailEnviado() {
        ArgumentCaptor<SolicitacaoEmail> captor = ArgumentCaptor.forClass(SolicitacaoEmail.class);
        verify(emailService).enviar(captor.capture());
        return captor.getValue();
    }

    @Test
    void processarEventoCobranca_PagamentoConfirmadoEnviaAConfirmacaoDoPedidoAoCliente() {
        // Arrange
        Pedido pedido = pedidoDeCartaoAguardandoPagamento(1L, 10, 2);
        when(pedidoRepository.findById(1L)).thenReturn(pedido);
        prepararCriacaoDeFrete();
        ItemProdutoPedido item = pedido.getProdutosAdicionados().getFirst();

        // Act
        pedidoService.processarEventoCobranca(1L, eventoCobranca(TipoEventoPagamento.CONFIRMADA, 1L));

        // Assert
        SolicitacaoEmail email = emailEnviado();
        assertThat(email.destinatario()).isSameAs(pedido.getCliente());
        assertThat(email.tipo()).isEqualTo(TipoEmailEnum.CONFIRMACAO_PEDIDO);
        assertThat(email.pedidoId()).isEqualTo(1L);
        assertThat(email.assunto()).isEqualTo("Pedido nº 1 confirmado");
        assertThat(email.variaveis())
                .containsEntry("numeroPedido", 1L)
                .containsEntry("valorFrete", pedido.getValorFrete())
                .containsEntry("valorTotal", pedido.getValorTotal())
                .containsEntry("formaPagamento", "Cartão de crédito")
                .containsEntry("linkPedido", "https://loja.test/web/conta/pedidos/1")
                .containsEntry("itens", List.of(new ItemEmail("Produto Teste", 2, item.getPrecoUnitario())));
    }

    @Test
    void processarEventoCobranca_ConfirmacaoDoPedidoComCupomMostraODesconto() {
        Pedido pedido = pedidoDeCartaoAguardandoPagamento(1L, 10, 2);
        pedido.setValorFrete(new BigDecimal("20.00"));
        pedido.aplicarCupom(7L, "NATAL", new br.com.fiap.rei_dos_piratas.domain.entity.cupom.AplicacaoCupom(
                List.of(new BigDecimal("10.00")), new BigDecimal("5.00")));
        when(pedidoRepository.findById(1L)).thenReturn(pedido);
        prepararCriacaoDeFrete();

        pedidoService.processarEventoCobranca(1L, eventoCobranca(TipoEventoPagamento.CONFIRMADA, 1L));

        assertThat(emailEnviado().variaveis())
                .containsEntry("codigoCupom", "NATAL")
                .hasEntrySatisfying("valorDesconto", v -> assertThat((BigDecimal) v).isEqualByComparingTo("15.00"));
    }

    @Test
    void processarEventoCobranca_ConfirmacaoDoPedidoSemCupomNaoTemDesconto() {
        Pedido pedido = pedidoDeCartaoAguardandoPagamento(1L, 10, 2);
        when(pedidoRepository.findById(1L)).thenReturn(pedido);
        prepararCriacaoDeFrete();

        pedidoService.processarEventoCobranca(1L, eventoCobranca(TipoEventoPagamento.CONFIRMADA, 1L));

        assertThat(emailEnviado().variaveis()).doesNotContainKeys("codigoCupom", "valorDesconto");
    }

    @ParameterizedTest
    @org.junit.jupiter.params.provider.CsvSource({"PIX, PIX", "BOLETO, Boleto", "CREDIT_CARD, Cartão de crédito"})
    void processarEventoCobranca_ConfirmacaoDoPedidoInformaAFormaDePagamento(TipoPagamentoEnum tipo, String forma) {
        Pedido pedido = pedidoAguardandoPagamento(tipo, 10);
        when(pedidoRepository.findById(1L)).thenReturn(pedido);
        prepararCriacaoDeFrete();

        pedidoService.processarEventoCobranca(1L, eventoCobranca(TipoEventoPagamento.RECEBIDA, 1L));

        assertThat(emailEnviado().variaveis()).containsEntry("formaPagamento", forma);
    }

    @Test
    void processarEventoCobranca_ConfirmacaoDoPedidoEhEnviadaForaDaTransacao() {
        Pedido pedido = pedidoDeCartaoAguardandoPagamento(1L, 10, 2);
        when(pedidoRepository.findById(1L)).thenReturn(pedido);
        prepararCriacaoDeFrete();
        List<Boolean> enviadoEmTransacao = new ArrayList<>();
        when(emailService.enviar(any())).thenAnswer(inv -> {
            enviadoEmTransacao.add(executor.dentroDeTransacao);
            return null;
        });

        pedidoService.processarEventoCobranca(1L, eventoCobranca(TipoEventoPagamento.CONFIRMADA, 1L));

        assertThat(enviadoEmTransacao).containsExactly(false);
    }

    @Test
    void processarEventoCobranca_FalhaNoEnvioDaConfirmacaoNaoDesfazOPagamentoNemANota() {
        Pedido pedido = pedidoDeCartaoAguardandoPagamento(1L, 10, 2);
        when(pedidoRepository.findById(1L)).thenReturn(pedido);
        prepararCriacaoDeFrete();
        when(emailService.enviar(any())).thenThrow(
                new br.com.fiap.rei_dos_piratas.domain.exceptions.EnvioEmailException("SMTP indisponível"));

        assertThatCode(() -> pedidoService.processarEventoCobranca(1L, eventoCobranca(TipoEventoPagamento.CONFIRMADA, 1L)))
                .doesNotThrowAnyException();
        assertThat(pedido.getStatus()).isEqualTo(StatusEnum.PREPARANDO_ENVIO);
        verify(emissaoNotaFiscalService).emitirNotaDeVenda(1L);
    }

    @Test
    void processarEventoCobranca_PagamentoRecebidoDePedidoJaLiberadoNaoReenviaAConfirmacao() {
        Pedido pedido = pedidoDeCartaoAguardandoPagamento(1L, 10, 2);
        pedido.setStatus(StatusEnum.PREPARANDO_ENVIO);
        when(pedidoRepository.findById(1L)).thenReturn(pedido);
        when(pedidoRepository.update(any(Pedido.class))).thenAnswer(invocation -> invocation.getArgument(0));

        pedidoService.processarEventoCobranca(1L, eventoCobranca(TipoEventoPagamento.RECEBIDA, 1L));

        verify(emailService, never()).enviar(any());
    }

    @Test
    void processarEventoCobranca_PagamentoDePedidoCanceladoNaoEnviaConfirmacao() {
        Pedido pedido = pedidoAguardandoPagamento(TipoPagamentoEnum.BOLETO, 10);
        pedido.setStatus(StatusEnum.CANCELADO);
        pedido.getPagamento().setValor(new BigDecimal("221.19"));
        when(pedidoRepository.findById(1L)).thenReturn(pedido);
        when(pedidoRepository.update(any(Pedido.class))).thenAnswer(invocation -> invocation.getArgument(0));

        pedidoService.processarEventoCobranca(1L, eventoCobranca(TipoEventoPagamento.RECEBIDA, 1L));

        verify(emailService, never()).enviar(any());
    }

    @Test
    void processarEventoCobranca_LogDaConfirmacaoNaoExpoeDadosDoCliente(
            org.springframework.boot.test.system.CapturedOutput saida) {
        Pedido pedido = pedidoDeCartaoAguardandoPagamento(1L, 10, 2);
        when(pedidoRepository.findById(1L)).thenReturn(pedido);
        prepararCriacaoDeFrete();
        when(emailService.enviar(any())).thenThrow(
                new br.com.fiap.rei_dos_piratas.domain.exceptions.EnvioEmailException("SMTP indisponível"));

        pedidoService.processarEventoCobranca(1L, eventoCobranca(TipoEventoPagamento.CONFIRMADA, 1L));

        assertThat(saida.getOut()).contains("[EMAIL-PEDIDO]")
                .doesNotContain(pedido.getCliente().getEmail())
                .doesNotContain(pedido.getCliente().getNomeCompleto());
    }

    // ---- E-mail de cancelamento do pedido ----

    private void estornoRegistraNoPedido(Pedido pedido) {
        when(estornoPagamentoService.estornar(eq(1L), any(), any())).thenAnswer(inv -> {
            java.util.function.Function<Pedido, Estorno> registrar = inv.getArgument(1);
            registrar.apply(pedido);
            return pedido;
        });
    }

    @Test
    void cancelarPedido_NaoPagoEnviaEmailDeCancelamentoSemEstorno() {
        Pedido pedido = pedidoParaCancelar(StatusEnum.AGUARDANDO_PAGAMENTO, StatusPagamentoEnum.PENDENTE, "pay_p");

        pedidoService.cancelarPedido(1L);

        SolicitacaoEmail email = emailEnviado();
        assertThat(email.destinatario()).isSameAs(pedido.getCliente());
        assertThat(email.tipo()).isEqualTo(TipoEmailEnum.CANCELAMENTO_PEDIDO);
        assertThat(email.pedidoId()).isEqualTo(1L);
        assertThat(email.assunto()).isEqualTo("Pedido nº 1 cancelado");
        assertThat(email.variaveis())
                .containsEntry("numeroPedido", 1L)
                .containsEntry("linkPedido", "https://loja.test/web/conta/pedidos/1")
                .doesNotContainKey("valorEstorno");
    }

    @Test
    void cancelarPedido_PagoEnviaEmailComOValorEstornado() {
        Pedido pedido = pedidoParaCancelar(StatusEnum.PREPARANDO_ENVIO, StatusPagamentoEnum.RECEBIDO, "pay_r");
        estornoRegistraNoPedido(pedido);

        pedidoService.cancelarPedido(1L);

        assertThat(emailEnviado().variaveis()).containsEntry("valorEstorno", new BigDecimal("221.19"));
    }

    @Test
    void cancelarPedido_EmailDeCancelamentoSaiForaDaTransacaoEDepoisDoFornecedor() {
        pedidoParaCancelar(StatusEnum.AGUARDANDO_PAGAMENTO, StatusPagamentoEnum.PENDENTE, "pay_p");
        List<String> ordem = new ArrayList<>();
        doAnswer(inv -> {
            ordem.add("cobranca");
            return null;
        }).when(gatewayPagamento).cancelarCobranca("pay_p");
        when(emailService.enviar(any())).thenAnswer(inv -> {
            ordem.add(executor.dentroDeTransacao ? "email-em-transacao" : "email");
            return null;
        });

        pedidoService.cancelarPedido(1L);

        assertThat(ordem).containsExactly("cobranca", "email");
    }

    @Test
    void cancelarPedido_FalhaNoEmailNaoImpedeOCancelamento() {
        pedidoParaCancelar(StatusEnum.AGUARDANDO_PAGAMENTO, StatusPagamentoEnum.PENDENTE, "pay_p");
        when(emailService.enviar(any())).thenThrow(
                new br.com.fiap.rei_dos_piratas.domain.exceptions.EnvioEmailException("SMTP indisponível"));

        Pedido cancelado = pedidoService.cancelarPedido(1L);

        assertThat(cancelado.getStatus()).isEqualTo(StatusEnum.CANCELADO);
    }

    @Test
    void cancelarPedido_RecusadoNaoEnviaEmail() {
        pedidoParaCancelar(StatusEnum.ENTREGUE, StatusPagamentoEnum.RECEBIDO, "pay_r");

        assertThatThrownBy(() -> pedidoService.cancelarPedido(1L)).isInstanceOf(WrongStatusException.class);

        verify(emailService, never()).enviar(any());
    }

    @Test
    void cancelarPedido_LogDoEmailNaoExpoeDadosDoCliente(org.springframework.boot.test.system.CapturedOutput saida) {
        Pedido pedido = pedidoParaCancelar(StatusEnum.AGUARDANDO_PAGAMENTO, StatusPagamentoEnum.PENDENTE, "pay_p");
        when(emailService.enviar(any())).thenThrow(
                new br.com.fiap.rei_dos_piratas.domain.exceptions.EnvioEmailException("SMTP indisponível"));

        pedidoService.cancelarPedido(1L);

        assertThat(saida.getOut()).contains("[EMAIL-PEDIDO]")
                .doesNotContain(pedido.getCliente().getEmail())
                .doesNotContain(pedido.getCliente().getNomeCompleto());
    }

    // ---- E-mail de cancelamento automático (vencimento e recusa assíncrona) ----

    @ParameterizedTest
    @org.junit.jupiter.params.provider.EnumSource(value = TipoPagamentoEnum.class, names = {"BOLETO", "PIX"})
    void processarEventoCobranca_VencidaEnviaEmailDeCancelamentoComOMotivo(TipoPagamentoEnum tipo) {
        Pedido pedido = pedidoAguardandoPagamento(tipo, 8);
        when(pedidoRepository.findById(1L)).thenReturn(pedido);
        when(pedidoRepository.update(any(Pedido.class))).thenAnswer(invocation -> invocation.getArgument(0));

        pedidoService.processarEventoCobranca(1L, eventoCobranca(TipoEventoPagamento.VENCIDA, 1L));

        SolicitacaoEmail email = emailEnviado();
        assertThat(email.destinatario()).isSameAs(pedido.getCliente());
        assertThat(email.tipo()).isEqualTo(TipoEmailEnum.CANCELAMENTO_PEDIDO);
        assertThat(email.pedidoId()).isEqualTo(1L);
        assertThat(email.assunto()).isEqualTo("Pedido nº 1 cancelado");
        assertThat(email.variaveis())
                .containsEntry("numeroPedido", 1L)
                .containsEntry("linkPedido", "https://loja.test/web/conta/pedidos/1")
                .containsEntry("motivo", "O prazo para pagamento terminou sem a confirmação do pagamento.")
                .doesNotContainKey("valorEstorno");
    }

    @Test
    void processarEventoCobranca_RecusaEnviaEmailDeCancelamentoSemOMotivoDoFornecedor() {
        Pedido pedido = pedidoDeCartaoAguardandoPagamento(1L, 8, 2);
        when(pedidoRepository.findById(1L)).thenReturn(pedido);
        when(pedidoRepository.update(any(Pedido.class))).thenAnswer(invocation -> invocation.getArgument(0));

        pedidoService.processarEventoCobranca(1L, eventoCobranca(TipoEventoPagamento.RECUSADA, 1L, "Saldo insuficiente"));

        SolicitacaoEmail email = emailEnviado();
        assertThat(email.tipo()).isEqualTo(TipoEmailEnum.CANCELAMENTO_PEDIDO);
        assertThat(email.variaveis())
                .containsEntry("motivo", "O pagamento com cartão não foi aprovado.")
                .doesNotContainValue("Saldo insuficiente")
                .doesNotContainKey("valorEstorno");
    }

    @Test
    void processarEventoCobranca_EmailDoCancelamentoPorVencimentoSaiForaDaTransacao() {
        Pedido pedido = pedidoAguardandoPagamento(TipoPagamentoEnum.BOLETO, 8);
        when(pedidoRepository.findById(1L)).thenReturn(pedido);
        when(pedidoRepository.update(any(Pedido.class))).thenAnswer(invocation -> invocation.getArgument(0));
        List<Boolean> enviadoEmTransacao = new ArrayList<>();
        when(emailService.enviar(any())).thenAnswer(inv -> {
            enviadoEmTransacao.add(executor.dentroDeTransacao);
            return null;
        });

        pedidoService.processarEventoCobranca(1L, eventoCobranca(TipoEventoPagamento.VENCIDA, 1L));

        assertThat(enviadoEmTransacao).containsExactly(false);
    }

    @ParameterizedTest
    @org.junit.jupiter.params.provider.EnumSource(value = TipoEventoPagamento.class, names = {"VENCIDA", "RECUSADA"})
    void processarEventoCobranca_CancelamentoAutomaticoDePedidoJaCanceladoNaoReenviaEmail(TipoEventoPagamento tipo) {
        Pedido pedido = pedidoDeCartaoAguardandoPagamento(1L, 10, 2);
        pedido.setStatus(StatusEnum.CANCELADO);
        when(pedidoRepository.findById(1L)).thenReturn(pedido);

        pedidoService.processarEventoCobranca(1L, eventoCobranca(tipo, 1L));

        verify(emailService, never()).enviar(any());
    }

    @Test
    void processarEventoCobranca_FalhaNoEmailDoVencimentoNaoDesfazOCancelamento(
            org.springframework.boot.test.system.CapturedOutput saida) {
        Pedido pedido = pedidoAguardandoPagamento(TipoPagamentoEnum.PIX, 8);
        when(pedidoRepository.findById(1L)).thenReturn(pedido);
        when(pedidoRepository.update(any(Pedido.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(emailService.enviar(any())).thenThrow(
                new br.com.fiap.rei_dos_piratas.domain.exceptions.EnvioEmailException("SMTP indisponível"));

        assertThatCode(() -> pedidoService.processarEventoCobranca(1L, eventoCobranca(TipoEventoPagamento.VENCIDA, 1L)))
                .doesNotThrowAnyException();

        assertThat(ultimoPedidoGravado().getStatus()).isEqualTo(StatusEnum.CANCELADO);
        assertThat(saida.getOut()).contains("[EMAIL-PEDIDO]")
                .doesNotContain(pedido.getCliente().getEmail())
                .doesNotContain(pedido.getCliente().getNomeCompleto());
    }

    @Test
    void fazerPedido_RecusaNoCheckoutNaoEnviaEmailDeCancelamento() {
        Pedido pedido = novoPedido(produtoComEstoque(10), TipoPagamentoEnum.CREDIT_CARD);
        prepararCriacaoDoPedido(pedido);
        prepararCartaoTokenizado();
        when(gatewayPagamento.criarCobranca(any())).thenThrow(new PagamentoRecusadoException("Transação não autorizada"));

        assertThatThrownBy(() -> pedidoService.fazerPedido(pedido, new PagamentoCartao(null, cartaoNovo, 1, "200.1.2.3")))
                .isInstanceOf(PagamentoRecusadoException.class);

        verify(emailService, never()).enviar(any());
    }

    @Test
    void fazerPedido_FalhaNaCobrancaNoCheckoutNaoEnviaEmailDeCancelamento() {
        Pedido pedido = novoPedido(produtoComEstoque(10), TipoPagamentoEnum.CREDIT_CARD);
        prepararCriacaoDoPedido(pedido);
        prepararCartaoTokenizado();
        when(gatewayPagamento.criarCobranca(any())).thenThrow(
                new br.com.fiap.rei_dos_piratas.domain.exceptions.ApiExternaException("Erro no Asaas"));

        assertThatThrownBy(() -> pedidoService.fazerPedido(pedido, new PagamentoCartao(null, cartaoNovo, 1, "200.1.2.3")))
                .isInstanceOf(br.com.fiap.rei_dos_piratas.domain.exceptions.ApiExternaException.class);

        verify(emailService, never()).enviar(any());
    }

    // ---- Cupom no pedido ----

    /** O CupomPedidoService (mock) aplica o desconto informado no único item. */
    private void cupomAplicaDesconto(String descontoItem) {
        doAnswer(inv -> {
            Pedido p = inv.getArgument(0);
            p.aplicarCupom(7L, "NATAL", new br.com.fiap.rei_dos_piratas.domain.entity.cupom.AplicacaoCupom(
                    List.of(new BigDecimal(descontoItem)), BigDecimal.ZERO));
            return null;
        }).when(cupomPedidoService).aplicar(any());
    }

    @Test
    void fazerPedido_ComCupomCobraOTotalLiquidoEReservaOUsoNaTransacao() {
        Pedido pedido = novoPedido(produtoComEstoque(10), TipoPagamentoEnum.PIX);
        pedido.setCodigoCupom("NATAL");
        prepararCriacaoDoPedido(pedido);
        cupomAplicaDesconto("20.00");
        List<Boolean> reservouEmTransacao = new ArrayList<>();
        doAnswer(inv -> {
            reservouEmTransacao.add(executor.dentroDeTransacao);
            assertThat(((Pedido) inv.getArgument(0)).getId()).isEqualTo(10L);
            return null;
        }).when(cupomPedidoService).registrarUso(any());

        Pedido resultado = pedidoService.fazerPedido(pedido, null);

        ArgumentCaptor<SolicitacaoCobranca> captor = ArgumentCaptor.forClass(SolicitacaoCobranca.class);
        verify(gatewayPagamento).criarCobranca(captor.capture());
        assertThat(captor.getValue().valor()).isEqualByComparingTo("201.19");
        assertThat(resultado.getValorTotal()).isEqualByComparingTo("201.19");
        assertThat(resultado.getPagamento().getValor()).isEqualByComparingTo("201.19");
        assertThat(resultado.getDescontoItens()).isEqualByComparingTo("20.00");
        assertThat(reservouEmTransacao).containsExactly(true);
        org.mockito.InOrder ordem = inOrder(cupomPedidoService, pedidoRepository, gatewayPagamento);
        ordem.verify(cupomPedidoService).aplicar(pedido);
        ordem.verify(pedidoRepository).create(any());
        ordem.verify(cupomPedidoService).registrarUso(any());
        ordem.verify(gatewayPagamento).criarCobranca(any());
    }

    @Test
    void fazerPedido_CupomRecusadoNaoGravaNaoBaixaEstoqueNemCobra() {
        Produto produto = produtoComEstoque(10);
        Pedido pedido = novoPedido(produto, TipoPagamentoEnum.PIX);
        pedido.setCodigoCupom("VENCIDO");
        prepararCriacaoDoPedido(pedido);
        doThrow(new RegraDeNegocioException("O cupom expirou.")).when(cupomPedidoService).aplicar(any());

        assertThatThrownBy(() -> pedidoService.fazerPedido(pedido, null))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage("O cupom expirou.");

        verify(pedidoRepository, never()).create(any());
        verify(gatewayPagamento, never()).criarCobranca(any());
        assertThat(produto.getEstoque()).isEqualTo(10);
    }

    @Test
    void fazerPedido_ParcelamentoUsaOTotalComDesconto() {
        Pedido pedido = novoPedido(produtoComEstoque(10), TipoPagamentoEnum.CREDIT_CARD);
        pedido.setCodigoCupom("NATAL");
        prepararCriacaoDoPedido(pedido);
        cupomAplicaDesconto("150.00"); // total 71,19: abaixo do mínimo de 100,00 para parcelar

        assertThatThrownBy(() -> pedidoService.fazerPedido(pedido, new PagamentoCartao(null, cartaoNovo, 2, "200.1.2.3")))
                .isInstanceOf(RegraDeNegocioException.class);
        verify(pedidoRepository, never()).create(any());
    }

    @Test
    void fazerPedido_CartaoComCupomReservaNaPrimeiraTransacao() {
        Pedido pedido = novoPedido(produtoComEstoque(10), TipoPagamentoEnum.CREDIT_CARD);
        pedido.setCodigoCupom("NATAL");
        prepararCriacaoDoPedido(pedido);
        prepararCartaoTokenizado();
        cupomAplicaDesconto("20.00");
        when(gatewayPagamento.criarCobranca(any())).thenReturn(cobrancaAprovada("pay_c", new BigDecimal("190.00")));
        List<Boolean> reservouEmTransacao = new ArrayList<>();
        doAnswer(inv -> {
            reservouEmTransacao.add(executor.dentroDeTransacao);
            return null;
        }).when(cupomPedidoService).registrarUso(any());

        pedidoService.fazerPedido(pedido, new PagamentoCartao(null, cartaoNovo, 1, "200.1.2.3"));

        assertThat(reservouEmTransacao).containsExactly(true);
        ArgumentCaptor<SolicitacaoCobranca> captor = ArgumentCaptor.forClass(SolicitacaoCobranca.class);
        verify(gatewayPagamento).criarCobranca(captor.capture());
        assertThat(captor.getValue().valor()).isEqualByComparingTo("201.19");
    }

    @Test
    void simularPedido_CalculaFreteDescontoETotalSemGravarNemReservar() {
        Produto produto = produtoComEstoque(10);
        Pedido pedido = novoPedido(produto, TipoPagamentoEnum.PIX);
        pedido.setCodigoCupom("NATAL");
        prepararCriacaoDoPedido(pedido);
        cupomAplicaDesconto("20.00");

        Pedido simulado = pedidoService.simularPedido(pedido);

        assertThat(simulado.getValorFrete()).isEqualByComparingTo("21.19");
        assertThat(simulado.getDescontoItens()).isEqualByComparingTo("20.00");
        assertThat(simulado.getValorTotal()).isEqualByComparingTo("201.19");
        assertThat(produto.getEstoque()).isEqualTo(10);
        verify(pedidoRepository, never()).create(any());
        verify(cupomPedidoService, never()).registrarUso(any());
        verifyNoInteractions(gatewayPagamento);
        verify(clienteService, never()).obterOuCriarClienteCobranca(any(), any());
    }

    @Test
    void simularPedido_ServicoDeFreteInexistenteERecusado() {
        Pedido pedido = new Pedido(criarCliente(), criarEndereco(criarCliente()),
                new ArrayList<>(List.of(new ItemProdutoPedido(produtoComEstoque(10), 2))), 99L, TipoPagamentoEnum.PIX);
        prepararCriacaoDoPedido(pedido);

        assertThatThrownBy(() -> pedidoService.simularPedido(pedido))
                .isInstanceOf(br.com.fiap.rei_dos_piratas.domain.exceptions.ResourceNotFoundException.class);
        verify(cupomPedidoService, never()).aplicar(any());
    }

    @Test
    void fazerPedido_SemCupomNaoMudaNada() {
        Pedido pedido = novoPedido(produtoComEstoque(10), TipoPagamentoEnum.PIX);
        prepararCriacaoDoPedido(pedido);

        Pedido resultado = pedidoService.fazerPedido(pedido, null);

        assertThat(resultado.getValorTotal()).isEqualByComparingTo("221.19");
        verify(cupomPedidoService).aplicar(pedido);
    }

    @Test
    void cancelarPedido_PendenteLiberaOUsoDoCupomNaTransacao() {
        pedidoParaCancelar(StatusEnum.AGUARDANDO_PAGAMENTO, StatusPagamentoEnum.PENDENTE, "pay_p");
        List<Boolean> liberouEmTransacao = new ArrayList<>();
        doAnswer(inv -> {
            liberouEmTransacao.add(executor.dentroDeTransacao);
            return null;
        }).when(cupomPedidoService).liberarUso(1L);

        pedidoService.cancelarPedido(1L);

        assertThat(liberouEmTransacao).containsExactly(true);
    }

    @Test
    void cancelarPedido_PagoLiberaOUsoJuntoComOEstorno() {
        Pedido pedido = pedidoParaCancelar(StatusEnum.PREPARANDO_ENVIO, StatusPagamentoEnum.CONFIRMADO, "pay_p");
        when(estornoPagamentoService.estornar(eq(1L), any(), anyString())).thenAnswer(inv -> {
            java.util.function.Function<Pedido, ?> registrar = inv.getArgument(1);
            registrar.apply(pedido);
            return pedido;
        });

        pedidoService.cancelarPedido(1L);

        verify(cupomPedidoService).liberarUso(1L);
    }

    @ParameterizedTest
    @org.junit.jupiter.params.provider.EnumSource(value = TipoPagamentoEnum.class, names = {"BOLETO", "PIX"})
    void processarEventoCobranca_VencidaLiberaOUsoDoCupom(TipoPagamentoEnum tipo) {
        Pedido pedido = pedidoAguardandoPagamento(tipo, 8);
        when(pedidoRepository.findById(1L)).thenReturn(pedido);
        when(pedidoRepository.update(any(Pedido.class))).thenAnswer(invocation -> invocation.getArgument(0));

        pedidoService.processarEventoCobranca(1L, eventoCobranca(TipoEventoPagamento.VENCIDA, 1L));

        verify(cupomPedidoService).liberarUso(1L);
    }

    @Test
    void processarEventoCobranca_RecusaLiberaOUsoUmaVezSo() {
        Pedido pedido = pedidoDeCartaoAguardandoPagamento(1L, 10, 2);
        when(pedidoRepository.findById(1L)).thenReturn(pedido);
        when(pedidoRepository.update(any(Pedido.class))).thenAnswer(invocation -> invocation.getArgument(0));

        pedidoService.processarEventoCobranca(1L, eventoCobranca(TipoEventoPagamento.RECUSADA, 1L));
        pedidoService.processarEventoCobranca(1L, eventoCobranca(TipoEventoPagamento.RECUSADA, 1L));

        verify(cupomPedidoService, times(1)).liberarUso(1L);
    }

    @Test
    void fazerPedido_CartaoRecusadoLiberaOUsoDoCupom() {
        Pedido pedido = novoPedido(produtoComEstoque(10), TipoPagamentoEnum.CREDIT_CARD);
        prepararCriacaoDoPedido(pedido);
        prepararCartaoTokenizado();
        when(gatewayPagamento.criarCobranca(any())).thenThrow(new PagamentoRecusadoException("Transação não autorizada"));

        assertThatThrownBy(() -> pedidoService.fazerPedido(pedido, new PagamentoCartao(null, cartaoNovo, 1, "200.1.2.3")))
                .isInstanceOf(PagamentoRecusadoException.class);

        verify(cupomPedidoService).liberarUso(10L);
    }

    @Test
    void fazerPedido_FalhaNaCobrancaDoCartaoLiberaOUsoDoCupom() {
        Pedido pedido = novoPedido(produtoComEstoque(10), TipoPagamentoEnum.CREDIT_CARD);
        prepararCriacaoDoPedido(pedido);
        prepararCartaoTokenizado();
        when(gatewayPagamento.criarCobranca(any())).thenThrow(new ApiExternaException("erro"));

        assertThatThrownBy(() -> pedidoService.fazerPedido(pedido, new PagamentoCartao(null, cartaoNovo, 1, "200.1.2.3")))
                .isInstanceOf(ApiExternaException.class);

        verify(cupomPedidoService).liberarUso(10L);
    }

    // ---- Expiração de pedidos de cartão sem cobrança ----

    private static final java.time.LocalDateTime LIMITE_EXPIRACAO = java.time.LocalDateTime.of(2026, 12, 21, 12, 0);

    /** Pedido de cartão aguardando pagamento cuja cobrança ficou sem resposta (sem id de cobrança). */
    private Pedido pedidoDeCartaoSemCobranca(int estoqueProduto) {
        Pedido pedido = pedidoDeCartaoAguardandoPagamento(1L, estoqueProduto, 2);
        pedido.getPagamento().setIdCobranca(null);
        when(pedidoRepository.findSemCobrancaCriadosAntes(LIMITE_EXPIRACAO)).thenReturn(List.of(1L));
        when(pedidoRepository.findById(1L)).thenReturn(pedido);
        when(pedidoRepository.update(any(Pedido.class))).thenAnswer(invocation -> invocation.getArgument(0));
        return pedido;
    }

    @Test
    void expirarPedidosDeCartao_SemCobrancaNoFornecedorCancelaEDevolveAsReservas() {
        Pedido pedido = pedidoDeCartaoSemCobranca(8);
        Produto produto = pedido.getProdutosAdicionados().getFirst().getProduto();
        when(gatewayPagamento.buscarCobrancaDoPedido(1L)).thenReturn(Optional.empty());

        int cancelados = pedidoService.expirarPedidosSemCobranca(LIMITE_EXPIRACAO);

        assertThat(cancelados).isEqualTo(1);
        Pedido gravado = ultimoPedidoGravado();
        assertThat(gravado.getStatus()).isEqualTo(StatusEnum.CANCELADO);
        assertThat(gravado.getPagamento().getStatus()).isEqualTo(StatusPagamentoEnum.CANCELADO);
        assertThat(produto.getEstoque()).isEqualTo(10);
        verify(cupomPedidoService).liberarUso(1L);
    }

    @Test
    void expirarPedidosDeCartao_ConsultaOFornecedorForaDaTransacao() {
        pedidoDeCartaoSemCobranca(8);
        when(gatewayPagamento.buscarCobrancaDoPedido(1L)).thenAnswer(inv -> {
            assertThat(executor.dentroDeTransacao).isFalse();
            return Optional.empty();
        });

        pedidoService.expirarPedidosSemCobranca(LIMITE_EXPIRACAO);

        verify(gatewayPagamento).buscarCobrancaDoPedido(1L);
    }

    @Test
    void expirarPedidosDeCartao_CanceladoEnviaEmailComOMotivoDepoisDaTransacao() {
        Pedido pedido = pedidoDeCartaoSemCobranca(8);
        when(gatewayPagamento.buscarCobrancaDoPedido(1L)).thenReturn(Optional.empty());
        doAnswer(inv -> {
            assertThat(executor.dentroDeTransacao).isFalse();
            return null;
        }).when(emailService).enviar(any());

        pedidoService.expirarPedidosSemCobranca(LIMITE_EXPIRACAO);

        SolicitacaoEmail email = emailEnviado();
        assertThat(email.destinatario()).isSameAs(pedido.getCliente());
        assertThat(email.tipo()).isEqualTo(TipoEmailEnum.CANCELAMENTO_PEDIDO);
        assertThat(email.variaveis()).containsEntry("motivo",
                "Não conseguimos confirmar o pagamento com a operadora do cartão.");
    }

    @ParameterizedTest
    @org.junit.jupiter.params.provider.EnumSource(value = TipoPagamentoEnum.class, names = {"BOLETO", "PIX"})
    void expirarPedidos_PixEBoletoSemCobrancaCancelamSemFalarDeCartaoNoEmail(TipoPagamentoEnum tipo) {
        Pedido pedido = pedidoDeCartaoSemCobranca(8);
        pedido.getPagamento().setTipo(tipo);
        when(gatewayPagamento.buscarCobrancaDoPedido(1L)).thenReturn(Optional.empty());

        assertThat(pedidoService.expirarPedidosSemCobranca(LIMITE_EXPIRACAO)).isEqualTo(1);

        assertThat(ultimoPedidoGravado().getStatus()).isEqualTo(StatusEnum.CANCELADO);
        assertThat(emailEnviado().variaveis()).containsEntry("motivo", "Não conseguimos gerar a cobrança do pedido.");
    }

    @Test
    void expirarPedidosDeCartao_FalhaNoEmailNaoDesfazOCancelamento() {
        pedidoDeCartaoSemCobranca(8);
        when(gatewayPagamento.buscarCobrancaDoPedido(1L)).thenReturn(Optional.empty());
        doThrow(new br.com.fiap.rei_dos_piratas.domain.exceptions.EnvioEmailException("smtp fora"))
                .when(emailService).enviar(any());

        int cancelados = pedidoService.expirarPedidosSemCobranca(LIMITE_EXPIRACAO);

        assertThat(cancelados).isEqualTo(1);
        assertThat(ultimoPedidoGravado().getStatus()).isEqualTo(StatusEnum.CANCELADO);
    }

    @Test
    void expirarPedidosDeCartao_CobrancaEncontradaGravaOIdEMantemPendente() {
        Pedido pedido = pedidoDeCartaoSemCobranca(8);
        Produto produto = pedido.getProdutosAdicionados().getFirst().getProduto();
        when(gatewayPagamento.buscarCobrancaDoPedido(1L)).thenReturn(Optional.of("pay_achada"));

        int cancelados = pedidoService.expirarPedidosSemCobranca(LIMITE_EXPIRACAO);

        assertThat(cancelados).isZero();
        Pedido gravado = ultimoPedidoGravado();
        assertThat(gravado.getStatus()).isEqualTo(StatusEnum.AGUARDANDO_PAGAMENTO);
        assertThat(gravado.getPagamento().getIdCobranca()).isEqualTo("pay_achada");
        assertThat(gravado.getPagamento().getStatus()).isEqualTo(StatusPagamentoEnum.PENDENTE);
        assertThat(produto.getEstoque()).isEqualTo(8);
        verify(emailService, never()).enviar(any());
    }

    @Test
    void expirarPedidosDeCartao_FornecedorSemRespostaNaoMexeNoPedido() {
        pedidoDeCartaoSemCobranca(8);
        when(gatewayPagamento.buscarCobrancaDoPedido(1L))
                .thenThrow(new br.com.fiap.rei_dos_piratas.domain.exceptions.CobrancaSemRespostaException("sem resposta"));

        int cancelados = pedidoService.expirarPedidosSemCobranca(LIMITE_EXPIRACAO);

        assertThat(cancelados).isZero();
        verify(pedidoRepository, never()).update(any());
    }

    @Test
    void expirarPedidosDeCartao_ErroNoFornecedorNaoMexeNoPedido() {
        pedidoDeCartaoSemCobranca(8);
        when(gatewayPagamento.buscarCobrancaDoPedido(1L)).thenThrow(new ApiExternaException("erro 500"));

        int cancelados = pedidoService.expirarPedidosSemCobranca(LIMITE_EXPIRACAO);

        assertThat(cancelados).isZero();
        verify(pedidoRepository, never()).update(any());
    }

    @Test
    void expirarPedidosDeCartao_FalhaEmUmPedidoNaoImpedeOsOutros() {
        Pedido segundo = pedidoDeCartaoAguardandoPagamento(2L, 8, 2);
        segundo.getPagamento().setIdCobranca(null);
        pedidoDeCartaoSemCobranca(8);
        when(pedidoRepository.findSemCobrancaCriadosAntes(LIMITE_EXPIRACAO)).thenReturn(List.of(1L, 2L));
        when(pedidoRepository.findById(2L)).thenReturn(segundo);
        when(gatewayPagamento.buscarCobrancaDoPedido(1L)).thenThrow(new br.com.fiap.rei_dos_piratas.domain.exceptions.CobrancaSemRespostaException("sem resposta"));
        when(gatewayPagamento.buscarCobrancaDoPedido(2L)).thenReturn(Optional.empty());

        int cancelados = pedidoService.expirarPedidosSemCobranca(LIMITE_EXPIRACAO);

        assertThat(cancelados).isEqualTo(1);
        assertThat(segundo.getStatus()).isEqualTo(StatusEnum.CANCELADO);
    }

    @Test
    void expirarPedidosDeCartao_PedidoPagoNoMeioDoCaminhoNaoECancelado() {
        Pedido pedido = pedidoDeCartaoSemCobranca(8);
        when(gatewayPagamento.buscarCobrancaDoPedido(1L)).thenAnswer(inv -> {
            // o evento de pagamento chega enquanto o fornecedor é consultado
            pedido.setStatus(StatusEnum.PREPARANDO_ENVIO);
            pedido.getPagamento().setIdCobranca("pay_evento");
            return Optional.empty();
        });

        int cancelados = pedidoService.expirarPedidosSemCobranca(LIMITE_EXPIRACAO);

        assertThat(cancelados).isZero();
        assertThat(pedido.getStatus()).isEqualTo(StatusEnum.PREPARANDO_ENVIO);
        verify(pedidoRepository, never()).update(any());
        verify(cupomPedidoService, never()).liberarUso(any());
    }

    @Test
    void expirarPedidosDeCartao_CobrancaJaGravadaPeloEventoNaoETrocada() {
        Pedido pedido = pedidoDeCartaoSemCobranca(8);
        when(gatewayPagamento.buscarCobrancaDoPedido(1L)).thenAnswer(inv -> {
            pedido.getPagamento().setIdCobranca("pay_evento");
            return Optional.of("pay_achada");
        });

        pedidoService.expirarPedidosSemCobranca(LIMITE_EXPIRACAO);

        assertThat(pedido.getPagamento().getIdCobranca()).isEqualTo("pay_evento");
        verify(pedidoRepository, never()).update(any());
    }

    @Test
    void expirarPedidosDeCartao_SemPedidosPresosNaoConsultaOFornecedor() {
        when(pedidoRepository.findSemCobrancaCriadosAntes(LIMITE_EXPIRACAO)).thenReturn(List.of());

        assertThat(pedidoService.expirarPedidosSemCobranca(LIMITE_EXPIRACAO)).isZero();

        verify(gatewayPagamento, never()).buscarCobrancaDoPedido(any());
    }
}
