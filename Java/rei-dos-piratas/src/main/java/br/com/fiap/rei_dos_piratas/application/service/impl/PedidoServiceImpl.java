package br.com.fiap.rei_dos_piratas.application.service.impl;

import br.com.fiap.rei_dos_piratas.application.service.*;
import br.com.fiap.rei_dos_piratas.domain.Enum.*;
import br.com.fiap.rei_dos_piratas.domain.entity.fiscal.NotaFiscal;
import br.com.fiap.rei_dos_piratas.domain.entity.*;
import br.com.fiap.rei_dos_piratas.domain.exceptions.ApiExternaException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.CobrancaSemRespostaException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.PagamentoRecusadoException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.ResourceNotFoundException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.WrongStatusException;
import br.com.fiap.rei_dos_piratas.domain.repository.DadosEmpresaRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.PedidoRepository;
import br.com.fiap.rei_dos_piratas.domain.gateway.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;

@Slf4j
public class PedidoServiceImpl implements PedidoService {

    /** Datas de negócio (ex.: entrega) no fuso da loja; o Jackson entrega OffsetDateTime em UTC. */
    private static final ZoneId FUSO_LOJA = ZoneId.of("America/Sao_Paulo");

    private final PedidoRepository repository;

    private final EstoqueService estoqueService;

    private final EnderecoService enderecoService;
    
    private final DadosEmpresaRepository dadosEmpresaRepository;

    private final FreteService freteService;
    private final GatewayFrete gatewayFrete;

    private final ClienteService clienteService;

    private final GatewayPagamento gatewayPagamento;
    private final UsuarioAtualService usuarioAtual;


    private final CartaoService cartaoService;
    private final RegraParcelamento regraParcelamento;
    private final RegraBoleto regraBoleto;
    private final ExecutorTransacional executorTransacional;
    private final EstornoPagamentoService estornoPagamentoService;
    private final EmissaoNotaFiscalService emissaoNotaFiscalService;
    private final NotaFiscalService notaFiscalService;
    private final EmailService emailService;
    private final CupomPedidoService cupomPedidoService;
    private final String urlLoja;

    public PedidoServiceImpl(PedidoRepository repository, EstoqueService estoqueService, EnderecoService enderecoService, DadosEmpresaRepository dadosEmpresaRepository, FreteService freteService, GatewayFrete gatewayFrete, ClienteService clienteService, GatewayPagamento gatewayPagamento, UsuarioAtualService usuarioAtual,
                             CartaoService cartaoService, RegraParcelamento regraParcelamento, RegraBoleto regraBoleto,
                             ExecutorTransacional executorTransacional, EstornoPagamentoService estornoPagamentoService,
                             EmissaoNotaFiscalService emissaoNotaFiscalService, NotaFiscalService notaFiscalService, EmailService emailService,
                             CupomPedidoService cupomPedidoService, String urlLoja) {
        this.cupomPedidoService = cupomPedidoService;
        this.emissaoNotaFiscalService = emissaoNotaFiscalService;
        this.notaFiscalService = notaFiscalService;
        this.cartaoService = cartaoService;
        this.regraParcelamento = regraParcelamento;
        this.regraBoleto = regraBoleto;
        this.executorTransacional = executorTransacional;
        this.estornoPagamentoService = estornoPagamentoService;
        this.usuarioAtual = usuarioAtual;
        this.repository = repository;
        this.estoqueService = estoqueService;
        this.enderecoService = enderecoService;
        this.dadosEmpresaRepository = dadosEmpresaRepository;
        this.freteService = freteService;
        this.gatewayFrete = gatewayFrete;
        this.clienteService = clienteService;
        this.gatewayPagamento = gatewayPagamento;
        this.emailService = emailService;
        this.urlLoja = urlLoja;
    }

    @Override
    public Page<Pedido> findAll(int pageNumber, int pageSize) {

        IdentidadeConta usuario = this.usuarioAtual.identidade();

        //Verifica se usuário é um funcionário procurando uma permissão comum a todos
        if (this.usuarioAtual.possuiPermissao("PEDIDO_WRITE")) {
            log.debug("Listando todos os pedidos (funcionário ID={}) — página={}, tamanho={}", usuario.id(), pageNumber, pageSize);
            return this.repository.listAll(pageNumber, pageSize);
        } else {
            log.debug("Listando pedidos do cliente ID={} — página={}, tamanho={}", usuario.id(), pageNumber, pageSize);
            return this.repository.listAllByClient(pageNumber, pageSize, usuario.id());
        }
    }

    @Override
    public Page<Pedido> findAllByStatus(int pageNumber, int pageSize, StatusEnum status) {
        log.debug("Listando pedidos por status={} — página={}, tamanho={}", status, pageNumber, pageSize);
        return this.repository.listAllByStatus(pageNumber, pageSize, status);
    }

    @Override
    public Pedido findById(Long id) {
        log.debug("Buscando pedido por ID={}", id);
        Pedido pedido;
        try {
            pedido = this.repository.findById(id);
        } catch (NoSuchElementException e) {
            log.warn("Pedido não encontrado: ID={}", id);
            throw new ResourceNotFoundException("Não foi possível encontrar um pedido com o id " + id);
        }

        this.validarAcessoAoPedido(pedido);
        return pedido;
    }

    private void validarAcessoAoPedido(Pedido pedido) {
        // Sem usuário autenticado: chamadas internas (webhooks, processamento de eventos)
        Optional<IdentidadeConta> identidade = this.usuarioAtual.identidadeSeAutenticado();
        if (identidade.isEmpty()) {
            return;
        }
        IdentidadeConta usuario = identidade.get();

        boolean funcionario = usuario.tipo() == TipoConta.FUNCIONARIO;
        boolean dono = pedido.getCliente() != null && usuario.id().equals(pedido.getCliente().getId());

        if (!funcionario && !dono) {
            log.warn("Acesso negado: pedido ID={} solicitado pelo usuário ID={}", pedido.getId(), usuario.id());
            throw new ResourceNotFoundException("Não foi possível encontrar um pedido com o id " + pedido.getId());
        }
    }

    @Override
    public Pedido fazerPedido(Pedido pedido) {
        return this.fazerPedido(pedido, null);
    }

    /**
     * Três passos para nunca haver cobrança sem pedido gravado, nem linha do produto ou do cupom travada enquanto o
     * fornecedor responde:
     * <ol>
     *   <li>T1: grava o pedido (estoque baixado, cupom reservado, AGUARDANDO_PAGAMENTO / PENDENTE) e confirma;</li>
     *   <li>sem transação: tokeniza (cartão) e cobra no fornecedor (até 60s, sem segurar conexão do banco);</li>
     *   <li>T2: relê o pedido (o evento do fornecedor pode ter chegado antes) e registra o resultado.</li>
     * </ol>
     * O frete e o cadastro do cliente no fornecedor vêm antes da T1, também sem transação.
     * Recusa grava CANCELADO + RECUSADO e propaga; erro do fornecedor (cobrança certamente não criada)
     * cancela e propaga; sem resposta, o pedido fica pendente e o evento de pagamento resolve (sem nova tentativa).
     * Não é {@code @Transactional}: as transações são abertas pelo {@link ExecutorTransacional}.
     */
    @Override
    public Pedido fazerPedido(Pedido pedido, PagamentoCartao pagamentoCartao) {
        if (!TipoPagamentoEnum.CREDIT_CARD.equals(pedido.getTipoPagamento())) {
            return this.fazerPedidoSemCartao(pedido);
        }

        if (pagamentoCartao == null) {
            log.warn("Pedido com pagamento por cartão sem dados do cartão — cliente ID={}", pedido.getCliente().getId());
            throw new RegraDeNegocioException("Informe o cartão de crédito para pagamento com cartão");
        }

        pedido.getPagamento().setParcelas(pagamentoCartao.parcelas());
        Pedido pedidoCriado = this.criarPedido(pedido);
        Long pedidoId = pedidoCriado.getId();

        CartaoCliente cartao;
        try {
            cartao = this.cartaoService.obterOuTokenizar(
                    pedidoCriado.getCliente(), pedidoCriado.getEnderecoEntrega(), pagamentoCartao);
        } catch (PagamentoRecusadoException e) {
            this.executorTransacional.emTransacaoSemRetorno(() -> this.registrarRecusaDoCartao(pedidoId, e.getMessage()));
            throw e;
        } catch (RuntimeException e) {
            // Nada foi cobrado: cancela para devolver o estoque
            this.executorTransacional.emTransacaoSemRetorno(() -> this.cancelarPorFalhaNaCobranca(pedidoId));
            throw e;
        }

        pedidoCriado.getPagamento().setCartao(cartao);
        SolicitacaoCobranca solicitacao = SolicitacaoCobranca.para(
                pedidoCriado, this.regraBoleto, LocalDate.now(FUSO_LOJA), pagamentoCartao.ipRemoto());

        CobrancaCriada cobranca;
        try {
            cobranca = this.gatewayPagamento.criarCobranca(solicitacao);
        } catch (PagamentoRecusadoException e) {
            this.executorTransacional.emTransacaoSemRetorno(() -> this.registrarRecusaDoCartao(pedidoId, e.getMessage()));
            throw e;
        } catch (CobrancaSemRespostaException e) {
            log.warn("Cobrança do pedido ID={} sem resposta do fornecedor — pedido mantido pendente até o evento de pagamento", pedidoId);
            return this.executorTransacional.emTransacao(() -> this.registrarCartaoDoPagamento(pedidoId, cartao));
        } catch (ApiExternaException e) {
            this.executorTransacional.emTransacaoSemRetorno(() -> this.cancelarPorFalhaNaCobranca(pedidoId));
            throw e;
        }

        return this.executorTransacional.emTransacao(() -> this.registrarCobrancaDoCartao(pedidoId, cartao, cobranca));
    }

    /** PIX e boleto: mesma sequência do cartão, sem tokenização. A cobrança nasce pendente. */
    private Pedido fazerPedidoSemCartao(Pedido pedido) {
        Pedido pedidoCriado = this.criarPedido(pedido);
        Long pedidoId = pedidoCriado.getId();
        // PIX/boleto: o Asaas não exige o IP do comprador
        SolicitacaoCobranca solicitacao = SolicitacaoCobranca.para(
                pedidoCriado, this.regraBoleto, LocalDate.now(FUSO_LOJA), null);

        CobrancaCriada cobranca;
        try {
            cobranca = this.gatewayPagamento.criarCobranca(solicitacao);
        } catch (CobrancaSemRespostaException e) {
            // A cobrança pode existir: não repete. O evento ou a rotina de expiração resolve
            log.warn("Cobrança do pedido ID={} sem resposta do fornecedor — pedido mantido pendente", pedidoId);
            return this.executorTransacional.emTransacao(() -> this.registrarVencimentoDoBoleto(pedidoId, solicitacao));
        } catch (ApiExternaException | PagamentoRecusadoException e) {
            this.executorTransacional.emTransacaoSemRetorno(() -> this.cancelarPorFalhaNaCobranca(pedidoId));
            throw e;
        }

        Pedido registrado = this.executorTransacional.emTransacao(
                () -> this.registrarCobrancaPendente(pedidoId, solicitacao, cobranca));
        if (registrado.getPagamento().getStatus() == StatusPagamentoEnum.CANCELADO) {
            // Cancelado enquanto o fornecedor respondia: quem cancelou ainda não tinha o id da cobrança
            this.cancelarCobrancaPendente(pedidoId, cobranca.idCobranca());
        }
        return registrado;
    }

    /** T2 de PIX/boleto: só os dados da cobrança. O status fica como está (o evento pode ter chegado antes). */
    private Pedido registrarCobrancaPendente(Long pedidoId, SolicitacaoCobranca solicitacao, CobrancaCriada cobranca) {
        Pedido pedido = this.repository.findById(pedidoId);
        Pagamento pagamento = pedido.getPagamento();
        if (pagamento.getIdCobranca() == null) {
            pagamento.setIdCobranca(cobranca.idCobranca());
        }
        pagamento.setValorLiquido(cobranca.valorLiquido());
        if (TipoPagamentoEnum.BOLETO.equals(solicitacao.tipo())) {
            pagamento.setUrlBoleto(cobranca.urlBoleto());
            pagamento.setDataVencimento(solicitacao.vencimento());
        }
        log.info("Cobrança registrada: pedido ID={}, cobrança ID={}, status do pagamento={}",
                pedidoId, pagamento.getIdCobranca(), pagamento.getStatus());
        return this.repository.update(pedido);
    }

    /** Sem resposta do fornecedor: guarda o vencimento pedido (o boleto pode existir) e mantém o resto como está. */
    private Pedido registrarVencimentoDoBoleto(Long pedidoId, SolicitacaoCobranca solicitacao) {
        Pedido pedido = this.repository.findById(pedidoId);
        if (!TipoPagamentoEnum.BOLETO.equals(solicitacao.tipo())) {
            return pedido;
        }
        pedido.getPagamento().setDataVencimento(solicitacao.vencimento());
        return this.repository.update(pedido);
    }

    /** Fora de transação. A falha não sobe: se a cobrança for paga mesmo assim, o pagamento é estornado. */
    private void cancelarCobrancaPendente(Long pedidoId, String idCobranca) {
        try {
            this.gatewayPagamento.cancelarCobranca(idCobranca);
        } catch (RuntimeException e) {
            log.warn("Não foi possível cancelar a cobrança {} do pedido ID={} no fornecedor: {} — se for paga, será estornada",
                    idCobranca, pedidoId, e.getMessage());
        }
    }

    /** T2 do cartão aprovado ou em análise. Idempotente com o evento de pagamento, que pode ter chegado antes. */
    private Pedido registrarCobrancaDoCartao(Long pedidoId, CartaoCliente cartao, CobrancaCriada cobranca) {
        Pedido pedido = this.repository.findById(pedidoId);
        Pagamento pagamento = pedido.getPagamento();
        pagamento.setCartao(cartao);
        if (pagamento.getIdCobranca() == null) {
            pagamento.setIdCobranca(cobranca.idCobranca());
        }
        pagamento.setValorLiquido(cobranca.valorLiquido());

        // Em análise de risco fica PENDENTE até o evento; nunca rebaixa um status já avançado pelo evento
        if (cobranca.confirmada() && pagamento.getStatus() == StatusPagamentoEnum.PENDENTE) {
            pagamento.setStatus(StatusPagamentoEnum.CONFIRMADO);
            if (pagamento.getDataConfirmacao() == null) {
                pagamento.setDataConfirmacao(LocalDateTime.now());
            }
        }

        log.info("Cobrança do cartão registrada: pedido ID={}, cobrança ID={}, status do pagamento={}",
                pedidoId, pagamento.getIdCobranca(), pagamento.getStatus());
        return this.repository.update(pedido);
    }

    /** Sem resposta do fornecedor: guarda o cartão usado e mantém o pedido como está. */
    private Pedido registrarCartaoDoPagamento(Long pedidoId, CartaoCliente cartao) {
        Pedido pedido = this.repository.findById(pedidoId);
        pedido.getPagamento().setCartao(cartao);
        return this.repository.update(pedido);
    }

    /** Recusa síncrona do cartão (tokenização ou cobrança); ignorada se um evento já tirou o pedido de AGUARDANDO_PAGAMENTO. */
    private void registrarRecusaDoCartao(Long pedidoId, String motivo) {
        Pedido pedido = this.repository.findById(pedidoId);
        if (pedido.getStatus() != StatusEnum.AGUARDANDO_PAGAMENTO) {
            log.info("Recusa síncrona ignorada para pedido ID={} — status atual={}", pedidoId, pedido.getStatus());
            return;
        }
        this.registrarRecusa(pedido, motivo);
    }

    /** O fornecedor respondeu com erro (não é recusa): a cobrança não existe, cancela e devolve o estoque. */
    private void cancelarPorFalhaNaCobranca(Long pedidoId) {
        Pedido pedido = this.repository.findById(pedidoId);
        if (pedido.getStatus() != StatusEnum.AGUARDANDO_PAGAMENTO) {
            return;
        }
        log.warn("Falha ao cobrar o pedido ID={} no fornecedor — cancelando e devolvendo estoque", pedidoId);
        this.devolverReservas(pedido);
        pedido.setStatus(StatusEnum.CANCELADO);
        pedido.getPagamento().setStatus(StatusPagamentoEnum.CANCELADO);
        this.repository.update(pedido);
    }

    private void registrarRecusa(Pedido pedido, String motivo) {
        log.warn("Pagamento com cartão recusado para pedido ID={} — cancelando pedido e devolvendo estoque", pedido.getId());
        this.devolverReservas(pedido);
        pedido.setStatus(StatusEnum.CANCELADO);
        pedido.getPagamento().setStatus(StatusPagamentoEnum.RECUSADO);
        pedido.getPagamento().setMotivoRecusa(motivo);
        this.repository.update(pedido);
    }

    @Override
    public Pedido simularPedido(Pedido pedido) {
        this.calcularValores(pedido);
        log.debug("[PEDIDO] Simulação: frete R${}, desconto R${}, total R${}", pedido.getValorFrete(),
                pedido.getDescontoItens().add(pedido.getDescontoFrete()), pedido.getValorTotal());
        return pedido;
    }

    /** Frete do serviço escolhido, desconto do cupom e total: o mesmo cálculo na simulação e na criação. */
    private void calcularValores(Pedido pedido) {
        log.debug("Consultando fretes disponíveis para CEP={} com {} produto(s)",
                pedido.getEnderecoEntrega().getCep(), pedido.getProdutosAdicionados().size());

        List<OpcaoFrete> fretes = this.freteService.calcularFreteProdutos(
                pedido.getEnderecoEntrega().getCep(),
                pedido.getProdutosAdicionados());

        log.debug("API de frete retornou {} opção(ões) de entrega", fretes.size());

        Optional<OpcaoFrete> consultaFrete = fretes
                .stream()
                .filter(frete -> frete.id().equals(pedido.getServicoEntrega()))
                .findFirst();

        if (consultaFrete.isEmpty()) {
            log.warn("Serviço de frete ID={} não encontrado entre as opções retornadas pela API", pedido.getServicoEntrega());
            throw new ResourceNotFoundException("Esse serviço de entrega não existe para esse serviço");
        }

        pedido.setValorFrete(consultaFrete.get().preco());
        // Antes do total: o cupom pode descontar os itens ou o frete (recusa aqui não grava nada)
        this.cupomPedidoService.aplicar(pedido);
        pedido.setValorTotal(pedido.calcularValorTotal());
    }

    /**
     * Prepara e grava o pedido. Frete e cadastro do cliente falam com fornecedores e ficam fora da transação; só a
     * gravação, a baixa do estoque e a reserva do cupom, que travam linhas, ficam nela (T1).
     */
    private Pedido criarPedido(Pedido pedido) {
        log.info("Iniciando criação de pedido para cliente ID={}, endereço de entrega CEP={}, serviço de frete ID={}",
                pedido.getCliente().getId(), pedido.getEnderecoEntrega().getCep(), pedido.getServicoEntrega());

        this.calcularValores(pedido);

        if (pedido.getPagamento() != null) {
            pedido.getPagamento().setValor(pedido.getValorTotal());
        }

        log.debug("Valor do frete definido: R${}, valor total do pedido: R${}", pedido.getValorFrete(), pedido.getValorTotal());

        if (TipoPagamentoEnum.CREDIT_CARD.equals(pedido.getTipoPagamento())) {
            this.regraParcelamento.validar(pedido.getValorTotal(), pedido.getPagamento().getParcelas());
        }

        this.estoqueService.conferirDisponibilidade(pedido);

        Cliente cliente = this.clienteService.obterOuCriarClienteCobranca(pedido.getCliente(), pedido.getEnderecoEntrega());
        pedido.setCliente(cliente);

        return this.executorTransacional.emTransacao(() -> this.gravarPedido(pedido));
    }

    /** T1. */
    private Pedido gravarPedido(Pedido pedido) {
        Pedido pedidoCriado = this.repository.create(pedido);
        // Mesma transação do pedido: se outra compra levou a última unidade, desfaz tudo
        this.estoqueService.baixarVenda(pedidoCriado);
        // Mesma transação do pedido: reserva atômica do uso; esgotado ou no limite do cliente desfaz tudo
        this.cupomPedidoService.registrarUso(pedidoCriado);
        pedidoCriado.setCodigoCupom(pedido.getCodigoCupom());

        log.info("Pedido criado com sucesso: ID={}, status={}, valor total=R${}",
                pedidoCriado.getId(), pedidoCriado.getStatus(), pedidoCriado.getValorTotal());

        return pedidoCriado;
    }

    /**
     * Libera o pedido pago para envio e solicita a nota de venda. O envio no Melhor Envio só é criado no
     * {@link #organizarPedidosParaEnvio}, com a nota autorizada. Só é chamado pelo evento de pagamento, dentro da
     * transação dele (por isso não tem {@code @Transactional} próprio).
     *
     * @return o e-mail de confirmação, montado aqui (cliente e itens são LAZY) e enviado depois do commit;
     *         {@code null} se o pedido não estava aguardando pagamento
     */
    private SolicitacaoEmail pagarPedido(Long id) {
        log.info("Iniciando pagamento do pedido ID={}", id);
        Pedido pedido = this.findById(id);

        if (pedido.getStatus() == StatusEnum.AGUARDANDO_PAGAMENTO) {
            pedido.setStatus(StatusEnum.PREPARANDO_ENVIO);
            if (pedido.getNotaFiscal() == null) {
                // Gravada junto com o pagamento; o envio ao emissor é feito depois do commit
                pedido.setNotaFiscal(NotaFiscal.venda(id));
            }

            this.repository.update(pedido);
            log.info("Pedido ID={} pago e liberado para envio (PREPARANDO_ENVIO)", id);
            return this.emailDeConfirmacao(pedido);
        }
        log.warn("Tentativa de pagamento rejeitada: pedido ID={} está no status={}, esperado={}",
                id, pedido.getStatus(), StatusEnum.AGUARDANDO_PAGAMENTO);
        return null;
    }

    /**
     * Cria no Melhor Envio o envio dos pedidos que ainda não têm (com a chave da NF-e de venda autorizada, exigida
     * no envio comercial) e compra os envios. Só organiza se todos os pedidos tiverem nota autorizada. As chamadas
     * ao fornecedor ficam fora de transação; cada envio criado é gravado numa transação própria, que relê o pedido.
     */
    @Override
    public String organizarPedidosParaEnvio(List<Long> pedidos) {
        log.info("Iniciando organização de {} pedido(s) para envio: IDs={}", pedidos.size(), pedidos);

        List<Pedido> pedidosParaOrganizacao = this.repository.findByIdsAndStatus(pedidos, StatusEnum.PREPARANDO_ENVIO);

        if (pedidosParaOrganizacao.isEmpty()) {
            log.warn("Nenhum pedido com status PREPARANDO_ENVIO encontrado na lista IDs={}", pedidos);
            throw new ResourceNotFoundException("Nenhum pedido encontrado com status PREPARANDO_ENVIO na lista passada");
        }

        List<Long> semNotaAutorizada = pedidosParaOrganizacao.stream()
                .filter(pedido -> pedido.getNotaFiscal() == null || !pedido.getNotaFiscal().autorizada())
                .map(Pedido::getId)
                .toList();
        if (!semNotaAutorizada.isEmpty()) {
            log.warn("Organização recusada: pedidos sem nota fiscal autorizada IDs={}", semNotaAutorizada);
            throw new RegraDeNegocioException("Pedido(s) sem nota fiscal autorizada: " + semNotaAutorizada
                    + ". Consulte a situação da nota antes de organizar o envio.");
        }

        List<UUID> pedidosFrete = new ArrayList<>();
        for (Pedido pedido : pedidosParaOrganizacao) {
            pedidosFrete.add(pedido.getPedidoFrete() != null ? pedido.getPedidoFrete() : this.criarEnvio(pedido));
        }

        log.debug("Comprando {} envio(s) no fornecedor de frete", pedidosFrete.size());
        ResultadoCompraEnvios compra = this.gatewayFrete.comprarEnvios(pedidosFrete);
        if (!compra.sucesso()) {
            log.warn("Compra dos fretes recusada pelo fornecedor: {}", compra.mensagemErro());
            return compra.mensagemErro();
        }

        List<Long> idsParaAtualizar = pedidosParaOrganizacao.stream().map(Pedido::getId).toList();
        this.executorTransacional.emTransacaoSemRetorno(
                () -> this.repository.updateStatusBatch(idsParaAtualizar, StatusEnum.AGUARDANDO_GERACAO_ETIQUETA));
        log.info("Fretes organizados para pedidos IDs={}", idsParaAtualizar);
        return null;
    }

    /** Cria o envio (fora de transação) e grava os dados dele no pedido relido. */
    private UUID criarEnvio(Pedido pedido) {
        SolicitacaoEnvio solicitacao = SolicitacaoEnvio.para(
                pedido, this.enderecoService.getEnderecoEmpresa(), this.dadosEmpresaRepository.get());
        EnvioCriado envio = this.gatewayFrete.criarEnvio(solicitacao);
        log.info("Envio criado para o pedido ID={} — pedidoFrete UUID={}, previsão de entrega em {} dias",
                pedido.getId(), envio.id(), envio.prazoMaximoDias());

        this.executorTransacional.emTransacaoSemRetorno(() -> {
            Pedido atual = this.findById(pedido.getId());
            if (atual.getPedidoFrete() == null) {
                this.enriquecerPedidoPorFrete(atual, envio);
            } else {
                // Outro "organizar" gravou antes: o envio criado agora sobra no carrinho e expira em 7 dias
                log.warn("Pedido ID={} já tinha envio {}; envio {} não usado", atual.getId(), atual.getPedidoFrete(), envio.id());
            }
        });
        return envio.id();
    }

    @Override
    public Map<Long, String> gerarEtiquetasParaEnvio(List<Long> pedidos) {
        log.info("Iniciando geração de etiquetas para {} pedido(s): IDs={}", pedidos.size(), pedidos);

        List<Pedido> pedidosParaOrganizacao = this.repository.findByIdsAndStatus(pedidos, StatusEnum.AGUARDANDO_GERACAO_ETIQUETA);

        if (pedidosParaOrganizacao.isEmpty()) {
            log.warn("Nenhum pedido com status AGUARDANDO_GERACAO_ETIQUETA encontrado na lista IDs={}", pedidos);
            throw new ResourceNotFoundException("Nenhum pedido encontrado com status AGUARDANDO_ETIQUETA na lista passada");
        }

        log.debug("{} pedido(s) elegível(is) para geração de etiqueta encontrado(s)", pedidosParaOrganizacao.size());

        Map<UUID, Long> freteParaPedidoMap = pedidosParaOrganizacao
                .stream()
                .collect(HashMap::new,
                    (map, pedido) -> map.put(pedido.getPedidoFrete(), pedido.getId()),
                    HashMap::putAll);

        List<UUID> pedidosFrete = pedidosParaOrganizacao
                .stream()
                .map(Pedido::getPedidoFrete)
                .toList();

        log.debug("Solicitando geração de etiquetas à API de frete para UUIDs: {}", pedidosFrete);
        Map<UUID, ResultadoEtiqueta> etiquetas = this.gatewayFrete.gerarEtiquetas(pedidosFrete);

        Map<Long, String> resultado = new HashMap<>();
        List<Long> pedidosComSucesso = new ArrayList<>();

        if (etiquetas != null && !etiquetas.isEmpty()) {
            etiquetas.forEach((freteId, etiqueta) -> {
                Long pedidoId = freteParaPedidoMap.get(freteId);
                if (pedidoId != null) {
                    if (etiqueta.gerada()) {
                        log.debug("Etiqueta gerada com sucesso para pedido ID={} (freteId={})", pedidoId, freteId);
                        resultado.put(pedidoId, "Etiqueta gerada com sucesso");
                        pedidosComSucesso.add(pedidoId);
                    } else {
                        log.warn("Falha ao gerar etiqueta para pedido ID={} (freteId={}): {}", pedidoId, freteId, etiqueta.mensagem());
                        resultado.put(pedidoId, "Erro ao gerar etiqueta: " + etiqueta.mensagem());
                    }
                }
            });
        } else {
            log.warn("API de frete não retornou dados individuais de etiqueta — aplicando erro genérico a todos os pedidos");
            pedidosParaOrganizacao.forEach(pedido ->
                resultado.put(pedido.getId(), "Erro ao processar geração de etiquetas")
            );
        }

        if (!pedidosComSucesso.isEmpty()) {
            this.repository.updateStatusBatch(pedidosComSucesso, StatusEnum.AGUARDANDO_POSTAGEM);
            log.info("{} pedido(s) com etiqueta gerada — status atualizado para AGUARDANDO_POSTAGEM: IDs={}", pedidosComSucesso.size(), pedidosComSucesso);
        }

        return resultado;
    }

    @Override
    public String imprimirEtiquetasEnvio(List<Long> pedidos) {
        log.info("Iniciando impressão de etiquetas para {} pedido(s): IDs={}", pedidos.size(), pedidos);

        List<Pedido> pedidosParaImpressao = this.repository.findByIdsAndStatus(pedidos, StatusEnum.AGUARDANDO_POSTAGEM);

        if (pedidosParaImpressao.isEmpty()) {
            log.warn("Nenhum pedido com status AGUARDANDO_POSTAGEM encontrado na lista IDs={}", pedidos);
            throw new ResourceNotFoundException("Nenhum pedido válido encontrado para impressão na lista passada");
        }

        List<UUID> pedidosFrete = pedidosParaImpressao
                .stream()
                .map(Pedido::getPedidoFrete)
                .toList();

        log.debug("Solicitando URL de impressão de etiquetas à API de frete para UUIDs: {}", pedidosFrete);
        String url = this.gatewayFrete.obterLinkImpressao(pedidosFrete);
        log.info("URL de impressão de etiquetas obtida com sucesso para {} pedido(s)", pedidosParaImpressao.size());
        return url;
    }

    @Transactional
    @Override
    public EfeitosRastreio rastreioPedidoWebhook(Pedido pedido, EventoRastreio evento) {
        StatusEnum statusAnterior = pedido.getStatus();

        // Sempre atualiza o status de entrega com o status vindo do payload
        pedido.setStatusEnvio(evento.statusEnvio());

        //Define variáveis de tracking quando elas chegam
        //Pode levar até um dia
        pedido.setTracking(evento.codigoRastreio());
        pedido.setTrackingUrl(evento.urlRastreio());

        switch (evento.tipo()) {

            case CRIADO:

                log.info("Etiqueta criada para pedido ID={} — protocolo={}, tracking={}",
                        pedido.getId(), evento.protocolo(), evento.codigoRastreio());
                break;

            case PAGO:
                // Etiqueta paga — status interno já gerenciado pelo fluxo de organizarPedidosParaEnvio
                log.debug("Etiqueta paga (order.released) para pedido ID={} — nenhuma ação interna necessária", pedido.getId());
                break;

            case ETIQUETA_GERADA:
                // Etiqueta gerada — status interno já gerenciado pelo fluxo de gerarEtiquetasParaEnvio
                log.debug("Etiqueta gerada (order.generated) para pedido ID={} — nenhuma ação interna necessária", pedido.getId());
                break;


            case RECEBIDO_PONTO:
                // Encomenda recebida em ponto de distribuição Pegaki — sem mudança de status interno
                log.info("Encomenda recebida em ponto de distribuição para pedido ID={}", pedido.getId());
                break;

            case POSTADO:
                // Encomenda postada → EM_TRANSITO, só a partir de uma etapa antes da postagem: evento atrasado
                // (ex.: depois do entregue) não faz o status voltar
                if (ANTES_DA_POSTAGEM.contains(pedido.getStatus())) {
                    pedido.setStatus(StatusEnum.EM_TRANSITO);
                    log.info("Encomenda postada — pedido ID={} atualizado para EM_TRANSITO", pedido.getId());
                } else {
                    log.warn("Postagem recebida para pedido ID={} no status={} — status mantido",
                            pedido.getId(), pedido.getStatus());
                }
                break;

            case ENTREGUE:
                // Encomenda entregue → status ENTREGUE + data de entrega vinda da API
                pedido.setStatus(StatusEnum.ENTREGUE);
                if (evento.dataEntrega() != null) {
                    pedido.setDataEntrega(evento.dataEntrega());
                }
                log.info("Encomenda entregue — pedido ID={} atualizado para ENTREGUE em {}", pedido.getId(), pedido.getDataEntrega());
                break;

            case NAO_ENTREGUE:
                // Tentativa de entrega falhou — apenas statusEnvio atualizado (já feito acima)
                log.warn("Tentativa de entrega falhou (order.undelivered) para pedido ID={} — statusEnvio atualizado para '{}'",
                        pedido.getId(), evento.statusEnvio());
                break;

            case PAUSADO:
                // Entrega interrompida, aguardando ação do destinatário — apenas statusEnvio
                log.warn("Entrega pausada (order.paused) para pedido ID={} — ação do destinatário necessária", pedido.getId());
                break;

            case SUSPENSO:
                // Encomenda suspensa — apenas statusEnvio
                log.warn("Encomenda suspensa (order.suspended) para pedido ID={}", pedido.getId());
                break;

            case CANCELADO:
                // Etiqueta cancelada (falha interna de nota, não cancelamento do pedido)
                // Retrocede para PREPARANDO_ENVIO para permitir geração de nova etiqueta
                pedido.setStatus(StatusEnum.PREPARANDO_ENVIO);
                pedido.setStatusEnvio(null);
                pedido.setTracking(null);
                pedido.setTrackingUrl(null);
                log.warn("Etiqueta cancelada (order.canceled) para pedido ID={} — campos de envio resetados, status revertido para PREPARANDO_ENVIO para nova emissão",
                        pedido.getId());
                break;

            case EXPIRADO:
                // Etiqueta expirada sem postagem (falha interna de nota, não cancelamento do pedido)
                // Mesmo tratamento do canceled: reabre o pedido para nova emissão de etiqueta
                pedido.setStatus(StatusEnum.PREPARANDO_ENVIO);
                pedido.setStatusEnvio(null);
                pedido.setTracking(null);
                pedido.setTrackingUrl(null);
                log.warn("Etiqueta expirada (order.expired) para pedido ID={} — campos de envio resetados, status revertido para PREPARANDO_ENVIO para nova emissão",
                        pedido.getId());
                break;

            default:
                log.warn("Evento de rastreio desconhecido recebido: event={}, pedidoFrete UUID={}", evento.tipoOriginal(), evento.envio());
                break;
        }

        this.repository.update(pedido);
        log.debug("Pedido ID={} persistido após processamento do evento '{}'", pedido.getId(), evento.tipoOriginal());
        return new EfeitosRastreio(this.emailDeRastreio(pedido, statusAnterior, evento));
    }

    /**
     * E-mail ao cliente só quando o evento muda o pedido agora: postado (vindo de uma etapa antes da postagem) ou
     * entregue.
     * Evento repetido ou fora de ordem não gera e-mail. Enviado pelo {@code RastreioService} depois do commit.
     */
    private SolicitacaoEmail emailDeRastreio(Pedido pedido, StatusEnum statusAnterior, EventoRastreio evento) {
        if (evento.tipo() == TipoEventoRastreio.POSTADO && ANTES_DA_POSTAGEM.contains(statusAnterior)) {
            Map<String, Object> variaveis = new HashMap<>();
            variaveis.put("numeroPedido", pedido.getId());
            variaveis.put("situacao", "Pedido enviado");
            variaveis.put("codigoRastreio", evento.codigoRastreio());
            variaveis.put("linkRastreio", evento.urlRastreio());
            variaveis.put("linkPedido", this.linkPedido(pedido));
            return new SolicitacaoEmail(pedido.getCliente(), TipoEmailEnum.ACOMPANHAMENTO_PEDIDO,
                    "Pedido nº " + pedido.getId() + " enviado", variaveis, pedido.getId(), List.of());
        }
        if (evento.tipo() == TipoEventoRastreio.ENTREGUE && statusAnterior != StatusEnum.ENTREGUE) {
            Map<String, Object> variaveis = new HashMap<>();
            variaveis.put("numeroPedido", pedido.getId());
            // Sem a data no evento, o dia em que a entrega foi informada (o modelo exige a data)
            variaveis.put("dataEntrega", pedido.getDataEntrega() != null
                    ? pedido.getDataEntrega() : LocalDate.now(ZoneId.of("America/Sao_Paulo")));
            variaveis.put("linkPedido", this.linkPedido(pedido));
            return new SolicitacaoEmail(pedido.getCliente(), TipoEmailEnum.ENTREGA_PEDIDO,
                    "Pedido nº " + pedido.getId() + " entregue", variaveis, pedido.getId(), List.of());
        }
        return null;
    }

    static final String MOTIVO_CANCELAMENTO_VENCIMENTO = "O prazo para pagamento terminou sem a confirmação do pagamento.";
    static final String MOTIVO_CANCELAMENTO_RECUSA = "O pagamento com cartão não foi aprovado.";
    static final String MOTIVO_CANCELAMENTO_SEM_CONFIRMACAO = "Não conseguimos confirmar o pagamento com a operadora do cartão.";
    static final String MOTIVO_CANCELAMENTO_SEM_COBRANCA = "Não conseguimos gerar a cobrança do pedido.";

    @Override
    public int expirarPedidosSemCobranca(LocalDateTime limite) {
        List<Long> ids = this.repository.findSemCobrancaCriadosAntes(limite);
        if (ids.isEmpty()) {
            return 0;
        }
        log.info("[EXPIRACAO-PEDIDO] {} pedido(s) sem cobrança para resolver", ids.size());
        int cancelados = 0;
        for (Long pedidoId : ids) {
            if (this.expirarPedidoSemCobranca(pedidoId)) {
                cancelados++;
            }
        }
        return cancelados;
    }

    /** Consulta o fornecedor fora de transação e grava o resultado relendo o pedido. Devolve se cancelou. */
    private boolean expirarPedidoSemCobranca(Long pedidoId) {
        Optional<String> cobranca;
        try {
            cobranca = this.gatewayPagamento.buscarCobrancaDoPedido(pedidoId);
        } catch (ApiExternaException e) {
            // CobrancaSemRespostaException também: tenta de novo na próxima rodada
            log.warn("[EXPIRACAO-PEDIDO] Consulta da cobrança do pedido ID={} falhou ({}); fica para a próxima rodada",
                    pedidoId, e.getClass().getSimpleName());
            return false;
        }

        if (cobranca.isPresent()) {
            this.executorTransacional.emTransacaoSemRetorno(() -> this.registrarCobrancaEncontrada(pedidoId, cobranca.get()));
            return false;
        }

        SolicitacaoEmail email = this.executorTransacional.emTransacao(() -> this.cancelarPorFaltaDeCobranca(pedidoId));
        if (email == null) {
            return false;
        }
        this.enviarEmailDoPedido(pedidoId, email);
        return true;
    }

    private boolean continuaSemCobranca(Pedido pedido) {
        return pedido.getStatus() == StatusEnum.AGUARDANDO_PAGAMENTO
                && pedido.getPagamento() != null
                && pedido.getPagamento().getIdCobranca() == null;
    }

    /** A cobrança existe no fornecedor: guarda o id e deixa o evento de pagamento decidir. */
    private void registrarCobrancaEncontrada(Long pedidoId, String idCobranca) {
        Pedido pedido = this.findById(pedidoId);
        if (!this.continuaSemCobranca(pedido)) {
            log.info("[EXPIRACAO-PEDIDO] Pedido ID={} já foi resolvido (status={}); nada a gravar", pedidoId, pedido.getStatus());
            return;
        }
        pedido.getPagamento().setIdCobranca(idCobranca);
        this.repository.update(pedido);
        log.info("[EXPIRACAO-PEDIDO] Cobrança do pedido ID={} encontrada no fornecedor; aguardando o evento", pedidoId);
    }

    /** Nenhuma cobrança foi criada: cancela, devolve estoque e cupom e monta o e-mail ao cliente. */
    private SolicitacaoEmail cancelarPorFaltaDeCobranca(Long pedidoId) {
        Pedido pedido = this.findById(pedidoId);
        if (!this.continuaSemCobranca(pedido)) {
            log.info("[EXPIRACAO-PEDIDO] Pedido ID={} já foi resolvido (status={}); não será cancelado", pedidoId, pedido.getStatus());
            return null;
        }
        log.info("[EXPIRACAO-PEDIDO] Cancelando pedido ID={}: a cobrança nunca foi criada", pedidoId);
        this.devolverReservas(pedido);
        pedido.setStatus(StatusEnum.CANCELADO);
        pedido.getPagamento().setStatus(StatusPagamentoEnum.CANCELADO);
        this.repository.update(pedido);
        String motivo = TipoPagamentoEnum.CREDIT_CARD.equals(pedido.getPagamento().getTipo())
                ? MOTIVO_CANCELAMENTO_SEM_CONFIRMACAO : MOTIVO_CANCELAMENTO_SEM_COBRANCA;
        return this.emailDeCancelamento(pedido, motivo, null);
    }

    private static final Set<StatusEnum> ANTES_DA_POSTAGEM = EnumSet.of(StatusEnum.PREPARANDO_ENVIO,
            StatusEnum.AGUARDANDO_GERACAO_ETIQUETA, StatusEnum.AGUARDANDO_POSTAGEM);

    private String linkPedido(Pedido pedido) {
        return this.urlLoja + "/web/conta/pedidos/" + pedido.getId();
    }

    @Override
    public Optional<Pedido> findByPedidoFrete(UUID pedidoFrete) {
        log.debug("Buscando pedido por pedidoFrete UUID={}", pedidoFrete);
        return this.repository.findByPedidoFrete(pedidoFrete);
    }


    /**
     * Cancela o pedido ainda não enviado e devolve o estoque. Pagamento já feito (confirmado ou recebido) é
     * estornado por inteiro, frete incluído; cobrança pendente é cancelada no fornecedor depois do commit
     * (se o cancelamento no fornecedor falhar e o cliente pagar mesmo assim, o pagamento tardio é estornado).
     * Não é {@code @Transactional}: as transações são abertas pelo {@link ExecutorTransacional}.
     */
    @Override
    public Pedido cancelarPedido(Long id) {
        log.info("Iniciando cancelamento do pedido ID={}", id);
        Pedido pedido = this.findById(id);

        if (pedido.getStatus() == StatusEnum.CANCELADO) {
            log.warn("Pedido ID={} já está cancelado", id);
            throw new WrongStatusException("O pedido já está cancelado.");
        } else if (pedido.getStatus() == StatusEnum.ENTREGUE) {
            log.warn("Pedido ID={} já foi entregue, cancelamento não permitido", id);
            throw new WrongStatusException("O pedido já foi entregue");
        } else if (pedido.getStatus() != StatusEnum.AGUARDANDO_PAGAMENTO && pedido.getStatus() != StatusEnum.PREPARANDO_ENVIO) {
            log.warn("Pedido ID={} não pode ser cancelado diretamente no status={} — devolução necessária", id, pedido.getStatus());
            throw new WrongStatusException("O pedido já foi tramitado. Para fazer o cancelamento, deve ser solicitada uma devolução.");
        }

        Pagamento pagamento = pedido.getPagamento();
        boolean pago = pagamento != null && (pagamento.getStatus() == StatusPagamentoEnum.CONFIRMADO
                || pagamento.getStatus() == StatusPagamentoEnum.RECEBIDO);
        if (pago) {
            log.info("Pedido ID={} já pago — cancelando com estorno do valor total", id);
            Pedido cancelado = this.estornoPagamentoService.estornar(id, pedidoAtual -> {
                this.marcarCancelado(pedidoAtual);
                return pedidoAtual.getPagamento().solicitarEstorno(
                        OrigemEstornoEnum.CANCELAMENTO, null, pedidoAtual.getPagamento().getValor());
            }, "Cancelamento do pedido " + id);
            if (pedido.getNotaFiscal() != null && pedido.getNotaFiscal().autorizada()) {
                this.cancelarNotaDeVenda(id);
            }
            this.enviarEmailDeCancelamento(pedido, pagamento.getValor());
            return cancelado;
        }

        boolean cobrancaPendente = pagamento != null && pagamento.getStatus() == StatusPagamentoEnum.PENDENTE;
        Pedido pedidoCancelado = this.executorTransacional.emTransacao(() -> {
            this.marcarCancelado(pedido);
            if (cobrancaPendente) {
                pagamento.setStatus(StatusPagamentoEnum.CANCELADO);
            }
            return this.repository.update(pedido);
        });
        log.info("Pedido ID={} cancelado com sucesso", id);

        if (cobrancaPendente && pagamento.getIdCobranca() != null) {
            this.cancelarCobrancaPendente(id, pagamento.getIdCobranca());
        }
        this.enviarEmailDeCancelamento(pedido, null);
        return pedidoCancelado;
    }

    /**
     * No fim do cancelamento, com tudo gravado (o método não tem transação aberta aqui). Falha no envio não sobe:
     * o pedido já foi cancelado (e estornado, se pago); o e-mail fica gravado sem data de envio.
     *
     * @param valorEstorno valor estornado, quando havia pagamento; {@code null} se não havia
     */
    private void enviarEmailDeCancelamento(Pedido pedido, BigDecimal valorEstorno) {
        this.enviarEmailDoPedido(pedido.getId(), this.emailDeCancelamento(pedido, null, valorEstorno));
    }

    /**
     * @param motivo        texto para o cliente (nunca a mensagem do fornecedor); {@code null} omite o motivo
     * @param valorEstorno  valor estornado, quando havia pagamento; {@code null} se não havia
     */
    private SolicitacaoEmail emailDeCancelamento(Pedido pedido, String motivo, BigDecimal valorEstorno) {
        Map<String, Object> variaveis = new HashMap<>();
        variaveis.put("numeroPedido", pedido.getId());
        variaveis.put("linkPedido", this.linkPedido(pedido));
        if (motivo != null) {
            variaveis.put("motivo", motivo);
        }
        if (valorEstorno != null) {
            variaveis.put("valorEstorno", valorEstorno);
        }
        return new SolicitacaoEmail(pedido.getCliente(), TipoEmailEnum.CANCELAMENTO_PEDIDO,
                "Pedido nº " + pedido.getId() + " cancelado", variaveis, pedido.getId(), List.of());
    }

    /**
     * A mercadoria não circulou (o pedido não foi enviado): a nota de venda é cancelada no emissor. A falha não
     * desfaz o cancelamento do pedido nem o estorno: a nota fica autorizada num pedido cancelado, para ação manual
     * (fora do prazo da SEFAZ o caminho é outro: cancelamento extemporâneo ou nota de devolução).
     */
    private void cancelarNotaDeVenda(Long pedidoId) {
        try {
            this.notaFiscalService.cancelarNotaDeVenda(pedidoId, NotaFiscal.JUSTIFICATIVA_PEDIDO_CANCELADO);
        } catch (RegraDeNegocioException | ApiExternaException e) {
            log.error("[NFE] Nota de venda do pedido cancelado ID={} não foi cancelada ({}): ação manual necessária",
                    pedidoId, e.getClass().getSimpleName());
        }
    }

    private void marcarCancelado(Pedido pedido) {
        this.devolverReservas(pedido);
        pedido.setStatus(StatusEnum.CANCELADO);
    }

    @Override
    public List<Estorno> listarEstornos(Long id) {
        // findById valida o acesso: só o dono do pedido ou funcionário
        Pedido pedido = this.findById(id);
        return pedido.getPagamento() == null ? List.of() : List.copyOf(pedido.getPagamento().getEstornos());
    }

    @Override
    public DadosBoleto obterBoleto(Long id) {
        log.info("Consultando boleto do pedido ID={}", id);
        Pedido pedido = this.findById(id);
        Pagamento pagamento = pedido.getPagamento();

        if (pagamento == null || !TipoPagamentoEnum.BOLETO.equals(pagamento.getTipo())) {
            throw new RegraDeNegocioException("O pedido não foi pago com boleto.");
        }
        if (pagamento.getIdCobranca() == null) {
            log.warn("Pedido ID={} não possui cobrança de boleto associada", id);
            throw new RegraDeNegocioException("O pedido não possui cobrança associada.");
        }

        // Linha digitável consultada na hora: o Asaas recomenda buscar de novo se valor/vencimento mudarem
        LinhaDigitavel linha = this.gatewayPagamento.obterLinhaDigitavel(pagamento.getIdCobranca());
        return new DadosBoleto(linha.linhaDigitavel(), linha.codigoBarras(), pagamento.getUrlBoleto(), pagamento.getDataVencimento());
    }

    @Override
    public QrCodePix obterQrCodeCobrancaPix(Long id) {
        log.info("Iniciando consulta de QR Code de cobrança do pedido ID={}", id);
        Pedido pedido = this.findById(id);

        if (pedido.getStatus() != StatusEnum.AGUARDANDO_PAGAMENTO) {
            log.warn("Pedido ID={} não está aguardando pagamento — status atual={}", id, pedido.getStatus());
            throw new WrongStatusException("O pedido não está aguardando pagamento.");
        }

        if (pedido.getPagamento() == null || pedido.getPagamento().getIdCobranca() == null) {
            log.warn("Pedido ID={} não possui cobrança associada — não é possível gerar QR Code", id);
            throw new RegraDeNegocioException("O pedido não possui cobrança associada.");
        }

        return this.gatewayPagamento.obterQrCodePix(pedido.getPagamento().getIdCobranca());
    }

    /** Cancelamento: devolve o estoque e o uso do cupom (os dois são idempotentes por chamada única do caminho). */
    private void devolverReservas(Pedido pedido) {
        this.estoqueService.devolverCancelamento(pedido);
        this.cupomPedidoService.liberarUso(pedido.getId());
    }

    /**
     * Marca o pagamento e libera o pedido para envio; idempotente (eventos podem repetir ou chegar fora de ordem).
     * Se a criação da cobrança ficou sem resposta, o pagamento não tem id da cobrança: usa o do evento.
     *
     * @return true quando o pagamento chegou para um pedido já cancelado e ainda não há estorno dele
     *         (o estorno é feito depois do commit, fora da transação do evento)
     */
    private EfeitosEvento registrarPagamento(Long pedidoId, StatusPagamentoEnum status, String idCobrancaDoEvento) {
        Pedido pedido = this.findById(pedidoId);
        Pagamento pagamento = pedido.getPagamento();
        if (pagamento != null && pagamento.getIdCobranca() == null && idCobrancaDoEvento != null) {
            log.info("Pagamento do pedido ID={} sem cobrança registrada — usando a cobrança {} do evento", pedidoId, idCobrancaDoEvento);
            pagamento.setIdCobranca(idCobrancaDoEvento);
        }
        // RECEBIDO não volta para CONFIRMADO; ESTORNADO não volta a ser pago
        if (pagamento != null && pagamento.getStatus() != StatusPagamentoEnum.RECEBIDO
                && pagamento.getStatus() != StatusPagamentoEnum.ESTORNADO) {
            pagamento.setStatus(status);
            if (pagamento.getDataConfirmacao() == null) {
                pagamento.setDataConfirmacao(LocalDateTime.now());
            }
        }

        // Grava antes: pagarPedido relê o pedido do repositório
        this.repository.update(pedido);

        if (pedido.getStatus() == StatusEnum.AGUARDANDO_PAGAMENTO) {
            return new EfeitosEvento(false, this.pagarPedido(pedidoId));
        }
        if (pedido.getStatus() == StatusEnum.CANCELADO && pagamento != null) {
            // Ex.: boleto compensado depois do vencimento. Não reativa (o estoque pode já ter sido vendido): estorna.
            boolean semEstornoAtivo = pagamento.getEstornos().stream()
                    .noneMatch(estorno -> estorno.getStatus() == StatusEstornoEnum.CONCLUIDO || estorno.getStatus().emAberto());
            boolean pago = pagamento.getStatus() == StatusPagamentoEnum.CONFIRMADO || pagamento.getStatus() == StatusPagamentoEnum.RECEBIDO;
            if (semEstornoAtivo && pago) {
                log.warn("Pagamento recebido para pedido CANCELADO ID={} (cobrança {}) — estornando automaticamente",
                        pedidoId, pagamento.getIdCobranca());
                return new EfeitosEvento(true, null);
            }
        }
        return EfeitosEvento.NENHUM;
    }

    /** Estorno total do pagamento que chegou depois do cancelamento do pedido. */
    private void estornarPagamentoTardio(Long pedidoId) {
        this.estornoPagamentoService.estornar(pedidoId,
                pedido -> pedido.getPagamento().solicitarEstorno(
                        OrigemEstornoEnum.CANCELAMENTO, null, pedido.getPagamento().getValor()),
                "Pagamento recebido após o cancelamento do pedido " + pedidoId);
    }

    /** Cobrança vencida sem pagamento (boleto/PIX): cancela e devolve o estoque uma única vez. */
    private SolicitacaoEmail registrarVencimento(Long pedidoId) {
        Pedido pedido = this.findById(pedidoId);
        if (pedido.getStatus() != StatusEnum.AGUARDANDO_PAGAMENTO) {
            log.info("Vencimento ignorado para pedido ID={} — status atual={}", pedidoId, pedido.getStatus());
            return null;
        }

        log.info("Cancelando pedido ID={} por cobrança vencida e devolvendo estoque", pedidoId);
        this.devolverReservas(pedido);
        pedido.setStatus(StatusEnum.CANCELADO);
        if (pedido.getPagamento() != null) {
            pedido.getPagamento().setStatus(StatusPagamentoEnum.CANCELADO);
        }
        this.repository.update(pedido);
        return this.emailDeCancelamento(pedido, MOTIVO_CANCELAMENTO_VENCIMENTO, null);
    }

    /** Recusa do cartão pelo Asaas (captura ou análise de risco): cancela e devolve o estoque uma única vez. */
    private SolicitacaoEmail registrarRecusaPorEvento(Long pedidoId, EventoPagamento evento) {
        Pedido pedido = this.findById(pedidoId);
        if (pedido.getStatus() != StatusEnum.AGUARDANDO_PAGAMENTO) {
            log.info("Recusa ignorada para pedido ID={} — status atual={}", pedidoId, pedido.getStatus());
            return null;
        }

        this.registrarRecusa(pedido, evento.motivoRecusaOuPadrao());
        // O motivo do Asaas fica só no pagamento: pode trazer detalhes do cartão
        return this.emailDeCancelamento(pedido, MOTIVO_CANCELAMENTO_RECUSA, null);
    }

    /**
     * Não é {@code @Transactional}: o evento é aplicado numa transação do {@link ExecutorTransacional} e, se for
     * pagamento de pedido já cancelado, o estorno roda depois do commit (sem chamar o fornecedor dentro da transação).
     */
    @Override
    public void processarEventoCobranca(Long pedidoId, EventoPagamento evento) {
        log.info("Processando evento de cobrança para pedido ID={} — evento={} ({})", pedidoId, evento.tipo(), evento.tipoOriginal());

        EfeitosEvento efeitos = this.executorTransacional.emTransacao(() -> this.aplicarEventoCobranca(pedidoId, evento));
        if (efeitos.estornar()) {
            this.estornarPagamentoTardio(pedidoId);
        }
        if (evento.tipo() == TipoEventoPagamento.CONFIRMADA || evento.tipo() == TipoEventoPagamento.RECEBIDA) {
            this.emitirNotaDeVenda(pedidoId);
        }
        if (efeitos.email() != null) {
            this.enviarEmailDoPedido(pedidoId, efeitos.email());
        }
    }

    /**
     * O que o evento deixou para depois do commit: estorno do pagamento tardio e o e-mail ao cliente (confirmação,
     * quando o evento liberou o pedido agora, ou cancelamento, quando venceu ou foi recusado agora; evento repetido
     * ou fora de ordem não reenvia).
     */
    private record EfeitosEvento(boolean estornar, SolicitacaoEmail email) {
        static final EfeitosEvento NENHUM = new EfeitosEvento(false, null);
    }

    /**
     * Fora de transação. Falha do provedor não desfaz o pagamento nem o cancelamento: o e-mail fica gravado sem
     * data de envio.
     */
    private void enviarEmailDoPedido(Long pedidoId, SolicitacaoEmail solicitacao) {
        try {
            this.emailService.enviar(solicitacao);
            log.info("[EMAIL-PEDIDO] E-mail {} enviado - pedido ID={}", solicitacao.tipo(), pedidoId);
        } catch (RuntimeException e) {
            log.error("[EMAIL-PEDIDO] Falha ao enviar e-mail {} - pedido ID={}, erro={}",
                    solicitacao.tipo(), pedidoId, e.getClass().getSimpleName());
        }
    }

    private SolicitacaoEmail emailDeConfirmacao(Pedido pedido) {
        List<ItemEmail> itens = pedido.getProdutosAdicionados().stream()
                .map(item -> new ItemEmail(item.getProduto().getNome(), item.getQuantidade(), item.getPrecoUnitario()))
                .toList();
        Map<String, Object> variaveis = new HashMap<>();
        variaveis.put("numeroPedido", pedido.getId());
        variaveis.put("itens", itens);
        variaveis.put("valorFrete", pedido.getValorFrete());
        variaveis.put("valorTotal", pedido.getValorTotal());
        if (pedido.getCupomId() != null) {
            variaveis.put("codigoCupom", pedido.getCodigoCupom());
            variaveis.put("valorDesconto", pedido.getDescontoItens().add(pedido.getDescontoFrete()));
        }
        variaveis.put("formaPagamento", descricaoFormaPagamento(pedido.getTipoPagamento()));
        variaveis.put("linkPedido", this.linkPedido(pedido));
        return new SolicitacaoEmail(pedido.getCliente(), TipoEmailEnum.CONFIRMACAO_PEDIDO,
                "Pedido nº " + pedido.getId() + " confirmado", variaveis, pedido.getId(), List.of());
    }

    /** Pedido sem pagamento registrado (legado) fica sem a forma no e-mail, em vez de impedir a liberação. */
    private static String descricaoFormaPagamento(TipoPagamentoEnum tipo) {
        if (tipo == null) {
            return null;
        }
        return switch (tipo) {
            case PIX -> "PIX";
            case BOLETO -> "Boleto";
            case CREDIT_CARD -> "Cartão de crédito";
        };
    }

    /**
     * A falha do emissor não desfaz nem reprocessa o pagamento: a nota continua aguardando emissão
     * e é enviada de novo (mesma chave de idempotência) no próximo evento de pagamento ou numa nova tentativa.
     */
    private void emitirNotaDeVenda(Long pedidoId) {
        try {
            this.emissaoNotaFiscalService.emitirNotaDeVenda(pedidoId);
        } catch (RegraDeNegocioException | ApiExternaException e) {
            log.warn("[NFE] Nota de venda do pedido ID={} não foi emitida agora ({}): continua aguardando emissão",
                    pedidoId, e.getClass().getSimpleName());
        }
    }

    private EfeitosEvento aplicarEventoCobranca(Long pedidoId, EventoPagamento evento) {
        switch (evento.tipo()) {
            case RECEBIDA -> {
                log.info("Pagamento recebido para pedido ID={}", pedidoId);
                return this.registrarPagamento(pedidoId, StatusPagamentoEnum.RECEBIDO, evento.idCobranca());
            }
            case CONFIRMADA -> {
                // Cartão: confirmado já libera o envio; o RECEBIDA só chega quando o valor é creditado (~30 dias)
                log.info("Pagamento confirmado para pedido ID={} — liberando para envio", pedidoId);
                return this.registrarPagamento(pedidoId, StatusPagamentoEnum.CONFIRMADO, evento.idCobranca());
            }
            case RECUSADA -> {
                log.warn("Pagamento com cartão recusado para pedido ID={} — evento={}", pedidoId, evento.tipoOriginal());
                return new EfeitosEvento(false, this.registrarRecusaPorEvento(pedidoId, evento));
            }
            case VENCIDA -> {
                log.info("Cobrança vencida sem pagamento para pedido ID={}", pedidoId);
                return new EfeitosEvento(false, this.registrarVencimento(pedidoId));
            }
            case CRIADA, AUTORIZADA, REMOVIDA ->
                    log.info("Evento {} sem efeito no pedido ID={}", evento.tipoOriginal(), pedidoId);
            default ->
                    log.warn("Evento de cobrança sem tratamento recebido: event={}, pedido ID={}", evento.tipoOriginal(), pedidoId);
        }
        return EfeitosEvento.NENHUM;
    }

    private Pedido enriquecerPedidoPorFrete(Pedido pedido, EnvioCriado envio) {
        pedido.setPedidoFrete(envio.id());
        pedido.setDataPrevisaoEntrega(LocalDate.now().plusDays(envio.prazoMaximoDias()));
        pedido.setProtocoloEnvio(envio.protocolo());
        log.debug("Pedido ID={} enriquecido: pedidoFrete UUID={}, previsão de entrega={}",
                pedido.getId(), envio.id(), pedido.getDataPrevisaoEntrega());
        return this.repository.update(pedido);
    }
}
