package br.com.fiap.rei_dos_piratas.integration;

import br.com.fiap.rei_dos_piratas.application.service.*;
import br.com.fiap.rei_dos_piratas.domain.Enum.*;
import br.com.fiap.rei_dos_piratas.domain.entity.*;
import br.com.fiap.rei_dos_piratas.domain.repository.*;
import br.com.fiap.rei_dos_piratas.infrastructure.external_interface.feign.asaas.CobrancaAppClient;
import br.com.fiap.rei_dos_piratas.infrastructure.external_interface.feign.asaas.TradutorEventoAsaas;
import br.com.fiap.rei_dos_piratas.infrastructure.external_interface.feign.asaas.dto.*;
import br.com.fiap.rei_dos_piratas.infrastructure.external_interface.feign.melhorenvio.TradutorEventoRastreio;
import br.com.fiap.rei_dos_piratas.infrastructure.external_interface.messaging.EventoRastreioListener;
import br.com.fiap.rei_dos_piratas.infrastructure.external_interface.feign.melhorenvio.dto.RastreioDataDto;
import br.com.fiap.rei_dos_piratas.infrastructure.external_interface.feign.melhorenvio.dto.RastreioWebhookDto;
import br.com.fiap.rei_dos_piratas.infrastructure.security.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import java.util.function.Supplier;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

// Sem @Transactional no teste: cada etapa precisa confirmar seus dados e poder rele-los em outra transacao.
@SpringBootTest(properties = {"spring.jpa.hibernate.ddl-auto=validate", "spring.jpa.open-in-view=false"})
class PedidoFluxoIntegrationTest {
    @Autowired EntityManager em;
    @Autowired PlatformTransactionManager manager;
    @Autowired PedidoService pedidos;
    @Autowired DevolucaoService devolucoes;
    @Autowired CarrinhoService carrinhos;
    @Autowired br.com.fiap.rei_dos_piratas.application.service.RastreioService rastreio;
    @Autowired ObjectMapper json;
    @Autowired ClienteRepository clientes;
    @Autowired ProdutoRepository produtos;
    @Autowired EnderecoRepository enderecos;
    @Autowired MotivoDevolucaoRepository motivos;
    @Autowired PedidoRepository pedidoRepo;
    @Autowired DevolucaoRepository devolucaoRepo;
    @MockBean FreteService fretes;
    @Autowired EstornoService estornos;
    @MockBean br.com.fiap.rei_dos_piratas.domain.gateway.GatewayFrete envios;
    @MockBean
    CobrancaAppClient cobranca;
    @MockBean br.com.fiap.rei_dos_piratas.domain.gateway.GatewayNfe nfe;
    @MockBean io.awspring.cloud.s3.S3Template s3;
    @MockBean br.com.fiap.rei_dos_piratas.domain.gateway.GatewayEmail gatewayEmail;
    @Autowired br.com.fiap.rei_dos_piratas.application.service.NotaFiscalService notasFiscais;
    @Autowired br.com.fiap.rei_dos_piratas.application.service.RastreioNfeService eventosNfe;
    TransactionTemplate tx;
    final UUID ida = UUID.fromString("123e4567-e89b-12d3-a456-426614174010");
    final UUID volta = UUID.fromString("123e4567-e89b-12d3-a456-426614174011");
    final String trackingUrl = "https://example.com/tracking/" + "a".repeat(440);

    <T> T banco(Supplier<T> action) { return tx.execute(status -> action.get()); }
    void sql(String sql) { em.createNativeQuery(sql).executeUpdate(); }
    Object valor(String sql) { return banco(() -> em.createNativeQuery(sql).getSingleResult()); }

    @BeforeEach
    void preparar() {
        tx = new TransactionTemplate(manager);
        banco(() -> {
            sql("INSERT INTO CARRINHOS (id) VALUES (9601)");
            sql("""
                INSERT INTO CLIENTES (id,user_name,nome_completo,email,senha,usuario_ativo,data_cadastro,
                    perfil_id,data_nascimento,sexo,cpf,celular,carrinho_id)
                VALUES (9601,'cliente_fluxo','Cliente Fluxo','fluxo@example.com','test',true,CURRENT_DATE,
                    (SELECT id FROM PERFIS WHERE nome='CLIENT'),'1990-01-01','M','52998224725','11987654321',9601)
                """);
            sql("""
                INSERT INTO ENDERECO (id,numero,cep,logradouro,bairro,endereco_ativo,cidade_id,cliente_id)
                VALUES (9601,100,'01001000','Rua Fluxo','Centro',true,(SELECT MIN(id) FROM CIDADES),9601)
                """);
            sql("""
                INSERT INTO PRODUTOS (id,nome,descricao,autor,categoria,endereco_imagem,preco,preco_original,
                    estoque,altura,largura,profundidade,peso,condicao,funcionario_id,informacao_fiscal_id)
                VALUES (9601,'Produto Fluxo Completo','Produto para testar o fluxo completo','Autor Teste',
                    'AVENTURA','https://example.com/manga.jpg',29.90,39.90,100,20,14,2,0.30,'NOVO',1,(SELECT id FROM INFORMACOES_FISCAIS WHERE nome = 'Padrão Shopee'))
                """);
            return null;
        });
        clienteLogado();
        when(cobranca.criarNovoCliente(any())).thenReturn(new ClienteCobrancaResponseDto(
                "customer","cus_000009601",LocalDate.now(),"Cliente Fluxo","52998224725","fluxo@example.com",null,
                "11987654321","Rua Fluxo","100","Centro","01001000","9601",true));
        // id_cobranca e unico em PAGAMENTOS: cada cobranca recebe um id novo, como no Asaas
        var proximaCobranca = new java.util.concurrent.atomic.AtomicInteger(9601);
        // Como no Asaas, a resposta traz o PDF do boleto (bankSlipUrl); só é usado quando o pedido é boleto
        // Como no Asaas, a resposta sempre traz o status: cartão aprovado na criação (CONFIRMED), PIX/boleto pendentes
        when(cobranca.criarNovaCobranca(any())).thenAnswer(inv -> new PagamentoCobrancaResponseDto(
                null,"pay_00000"+proximaCobranca.get(),null,null,null,null,null,new BigDecimal("98.95"),
                null,null,null,null,null,statusAsaas(inv.getArgument(0)),null,null,null,null,null,null,null,null,
                null,null,null,null,null,null,null,"https://sandbox.asaas.com/b/pdf/pay_00000"+proximaCobranca.getAndIncrement(),null,null));
        when(fretes.calcularFreteProdutos(anyString(), anyList())).thenReturn(List.of(
                new br.com.fiap.rei_dos_piratas.domain.gateway.OpcaoFrete(1L,"Entrega",new BigDecimal("10.25"),null,null,"BRL",3,null)));
        when(envios.criarEnvio(any())).thenReturn(new br.com.fiap.rei_dos_piratas.domain.gateway.EnvioCriado(ida,"PROTOCOLO-IDA",new BigDecimal("10.25"),3));
        when(envios.comprarEnvios(anyList())).thenReturn(new br.com.fiap.rei_dos_piratas.domain.gateway.ResultadoCompraEnvios(null));
        when(envios.gerarEtiquetas(anyList())).thenReturn(Map.of(ida,new br.com.fiap.rei_dos_piratas.domain.gateway.ResultadoEtiqueta(true,"OK")));
        when(envios.obterLinkImpressao(anyList())).thenReturn("https://example.com/etiquetas");
        // id_documento é único em NOTAS_FISCAIS: cada emissão recebe um id novo, como na SysVelox
        var proximoDocumento = new java.util.concurrent.atomic.AtomicInteger(9601);
        when(nfe.emitir(any())).thenAnswer(inv -> new br.com.fiap.rei_dos_piratas.domain.gateway.NotaFiscalAceita(
                "nf_fluxo_" + proximoDocumento.getAndIncrement(), br.com.fiap.rei_dos_piratas.domain.Enum.StatusNotaFiscalEnum.PROCESSANDO));
        when(envios.criarEnvioReverso(any())).thenReturn(new br.com.fiap.rei_dos_piratas.domain.gateway.EnvioCriado(volta,"PROTOCOLO-VOLTA",new BigDecimal("12.35"),3));
    }

    @AfterEach
    void limpar() {
        banco(() -> {
            sql("DELETE FROM EVENTOS_EXTERNOS WHERE origem IN ('SYSVELOX', 'MELHOR_ENVIO')");
            sql("DELETE FROM EMAILS WHERE cliente_id=9601");
            sql("DELETE FROM NOTAS_FISCAIS WHERE pedido_id IN (SELECT id FROM PEDIDOS WHERE cliente_id=9601)");
            sql("DELETE FROM ESTORNOS WHERE pagamento_id IN (SELECT id FROM PAGAMENTOS WHERE pedido_id IN (SELECT id FROM PEDIDOS WHERE cliente_id=9601))");
            sql("DELETE FROM PAGAMENTOS WHERE pedido_id IN (SELECT id FROM PEDIDOS WHERE cliente_id=9601)");
            sql("DELETE FROM CARTOES_CLIENTE WHERE cliente_id=9601");
            sql("DELETE FROM MOVIMENTACOES_ESTOQUE WHERE produto_id IN (9601, 9602)");
            sql("DELETE FROM DEVOLUCAO_ITENS WHERE devolucao_id IN (SELECT id FROM DEVOLUCOES WHERE pedido_id IN (SELECT id FROM PEDIDOS WHERE cliente_id=9601))");
            sql("DELETE FROM DEVOLUCOES WHERE pedido_id IN (SELECT id FROM PEDIDOS WHERE cliente_id=9601)");
            sql("DELETE FROM USOS_CUPOM WHERE cliente_id=9601");
            sql("DELETE FROM PEDIDO_PRODUTO WHERE pedido_id IN (SELECT id FROM PEDIDOS WHERE cliente_id=9601)");
            sql("DELETE FROM PEDIDOS WHERE cliente_id=9601");
            sql("DELETE FROM CARRINHO_PRODUTO WHERE carrinho_id=9601");
            sql("DELETE FROM ENDERECO WHERE id=9601");
            sql("DELETE FROM CLIENTES WHERE id=9601");
            sql("DELETE FROM CARRINHOS WHERE id=9601");
            sql("DELETE FROM PRODUTOS WHERE id IN (9601, 9602)");
            sql("DELETE FROM CUPONS WHERE id=9601");
            return null;
        });
        SecurityContextHolder.clearContext();
    }

    void clienteLogado() { autenticar(9601L,TipoConta.CLIENTE,List.of("ROLE_PEDIDO_READ")); }
    void funcionarioLogado() { autenticar(1L,TipoConta.FUNCIONARIO,List.of("ROLE_PEDIDO_WRITE")); }
    void autenticar(Long id, TipoConta tipo, List<String> roles) {
        var user = new CustomUserDetails(id,"test","test",roles.stream().map(SimpleGrantedAuthority::new).toList(),tipo,true);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(user,null,user.getAuthorities()));
    }
    Pedido novoPedido() { return novoPedido(TipoPagamentoEnum.PIX); }
    Pedido novoPedido(TipoPagamentoEnum tipoPagamento) {
        return banco(() -> new Pedido(clientes.findById(9601L),enderecos.findById(9601L),
                List.of(new ItemProdutoPedido(produtos.findById(9601L),3)),1L,tipoPagamento));
    }
    PagamentoCartao cartaoNovo() {
        return new PagamentoCartao(null,new DadosCartaoCredito("CLIENTE FLUXO","4111111111111234","12","2030","987"),1,"200.1.2.3");
    }
    Pedido criar() { return pedidos.fazerPedido(novoPedido()); }
    /** Confirmação do pagamento como chega do Asaas: é o que libera o pedido para envio. */
    void pagar(Pedido pedido) {
        pedidos.processarEventoCobranca(pedido.getId(), eventoCobranca("PAYMENT_CONFIRMED", pedidos.findById(pedido.getId())));
    }
    /** A SysVelox autoriza a nota de venda (consulta), com o XML guardado no bucket de notas. */
    void autorizarNota(Pedido pedido) {
        when(nfe.consultar(any())).thenAnswer(inv -> new br.com.fiap.rei_dos_piratas.domain.gateway.SituacaoNotaFiscal(
                inv.getArgument(0), br.com.fiap.rei_dos_piratas.domain.Enum.StatusNotaFiscalEnum.AUTORIZADA,
                123, 1, "35261145920661000173550010000001231000001234", "135260000000001", null, null));
        when(nfe.baixarXml(any())).thenReturn("<nfeProc/>".getBytes());
        notasFiscais.atualizarSituacao(pedido.getId());
    }
    /** Pago e com nota autorizada: pronto para o funcionário organizar o envio. */
    void pagarEAutorizar(Pedido pedido) {
        pagar(pedido);
        autorizarNota(pedido);
    }
    Pedido entregue() throws Exception {
        Pedido pedido = criar();
        pagarEAutorizar(pedido);
        pedidos.organizarPedidosParaEnvio(List.of(pedido.getId()));
        evento(ida,"order.delivered");
        return pedidos.findById(pedido.getId());
    }
    void evento(UUID uuid,String nome) throws Exception {
        var data = new RastreioDataDto(uuid.toString(),"PROTOCOLO",nome,"TRACK123",null,
                OffsetDateTime.now(),OffsetDateTime.now(),OffsetDateTime.now(),OffsetDateTime.now(),
                OffsetDateTime.now(),null,null,trackingUrl);
        String body = json.writeValueAsString(new RastreioWebhookDto(nome,data));
        // Mesmo caminho da fila (o listener só vira bean com SQS ligado; a Lambda já validou o HMAC)
        new EventoRastreioListener(new TradutorEventoRastreio(json), rastreio).onMessage(body);
    }
    Devolucao solicitar(Pedido pedido, String codigo) {
        MotivoDevolucao motivo = banco(() -> motivos.findById(((Number)em.createNativeQuery(
                "SELECT id FROM MOTIVOS_DEVOLUCAO WHERE codigo=:codigo").setParameter("codigo",codigo).getSingleResult()).longValue()));
        var devolucao = new Devolucao(pedido,motivo,"Produto para devolucao",
                List.of(new ItemDevolucao(null,pedido.getProdutosAdicionados().getFirst(),1)));
        devolucao.setServicoEntrega(1L);
        return devolucoes.solicitarDevolucao(devolucao);
    }

    @Test
    void fluxoCompletoComItensFreteEtiquetasRastreioEDevolucao() throws Exception {
        Pedido criado = criar();
        assertThat(pedidos.findById(criado.getId()).getValorTotal()).isEqualByComparingTo("99.95");
        assertThat(pedidos.findById(criado.getId()).getPagamento().getIdCobranca()).isEqualTo("pay_000009601");
        assertThat(pedidos.findById(criado.getId()).getTipoPagamento()).isEqualTo(TipoPagamentoEnum.PIX);
        assertThat(banco(() -> clientes.findById(9601L)).getIdCobranca()).isEqualTo("cus_000009601");
        assertThat(pedidos.findById(criado.getId()).getProdutosAdicionados()).hasSize(1);
        assertThat(((Number)valor("SELECT estoque FROM PRODUTOS WHERE id=9601")).intValue()).isEqualTo(97);
        Long itemId = pedidos.findById(criado.getId()).getProdutosAdicionados().getFirst().getId();
        pagar(criado);
        // o envio só entra no Melhor Envio no "organizar", com a nota autorizada
        assertThat(pedidos.findByPedidoFrete(ida)).isEmpty();
        autorizarNota(criado);
        funcionarioLogado();
        assertThat(pedidos.findAll(0,10).pageItems()).extracting(Pedido::getId).contains(criado.getId());
        assertThat(pedidos.organizarPedidosParaEnvio(List.of(criado.getId()))).isNull();
        assertThat(pedidos.findByPedidoFrete(ida)).isPresent();
        assertThat(pedidos.findById(criado.getId()).getStatus()).isEqualTo(StatusEnum.AGUARDANDO_GERACAO_ETIQUETA);
        assertThat(pedidos.gerarEtiquetasParaEnvio(List.of(criado.getId()))).containsKey(criado.getId());
        assertThat(pedidos.findById(criado.getId()).getStatus()).isEqualTo(StatusEnum.AGUARDANDO_POSTAGEM);
        assertThat(pedidos.imprimirEtiquetasEnvio(List.of(criado.getId()))).isEqualTo("https://example.com/etiquetas");
        evento(ida,"order.posted");
        assertThat(pedidos.findById(criado.getId()).getStatus()).isEqualTo(StatusEnum.EM_TRANSITO);
        evento(ida,"order.delivered");
        Pedido entregue = pedidos.findById(criado.getId());
        assertThat(entregue.getStatus()).isEqualTo(StatusEnum.ENTREGUE);
        assertThat(entregue.getDataEntrega()).isEqualTo(LocalDate.now(ZoneId.of("America/Sao_Paulo")));
        assertThat(entregue.getTrackingUrl()).isEqualTo(trackingUrl);
        assertThat(entregue.getProdutosAdicionados().getFirst().getId()).isEqualTo(itemId);
        assertThat(entregue.getProdutosAdicionados().getFirst().getPrecoUnitario()).isEqualByComparingTo("29.90");
        Devolucao devolucao = solicitar(entregue,"PRODUTO_DEFEITUOSO");
        assertThat(devolucoes.findById(devolucao.getId()).getStatus()).isEqualTo(StatusDevolucaoEnum.EM_ANALISE);
        devolucoes.aprovarDevolucao(devolucao.getId());
        assertThat(devolucoes.findByPedidoFrete(volta)).isPresent();
        assertThat(devolucoes.organizarDevolucoesParaEnvio(List.of(devolucao.getId()))).isNull();
        evento(volta,"order.posted");
        assertThat(devolucoes.findById(devolucao.getId()).getStatus()).isEqualTo(StatusDevolucaoEnum.EM_RETORNO);
        evento(volta,"order.delivered");
        var finalizada = devolucoes.findById(devolucao.getId());
        assertThat(finalizada.getStatus()).isEqualTo(StatusDevolucaoEnum.RETORNADO);
        assertThat(finalizada.getDataConclusao()).isEqualTo(LocalDate.now(ZoneId.of("America/Sao_Paulo")));
        assertThat(finalizada.getTrackingUrl()).isEqualTo(trackingUrl);
        assertThat(finalizada.getItens().getFirst().getPrecoUnitario()).isEqualByComparingTo("29.90");
        assertThat(finalizada.getValorTotal()).isEqualByComparingTo("42.25");
        assertThat(devolucoes.findAllByPedido(0,10,criado.getId()).pageItems()).hasSize(1);
        assertThat(devolucoes.findAllByStatus(0,10,StatusDevolucaoEnum.RETORNADO).pageItems()).hasSize(1);
    }

    @Test
    void migracaoDeDevolucaoLegadaPreservaMotivoECorrigeStatus() {
        var pedido = criar();
        banco(() -> {
            em.createNativeQuery("""
                INSERT INTO DEVOLUCOES (pedido_id,motivo,motivo_devolucao_id,data_solicitacao,status)
                VALUES (:pedido,'PRODUTO_DEFEITUOSO',
                    (SELECT id FROM MOTIVOS_DEVOLUCAO WHERE codigo='PRODUTO_DEFEITUOSO'),
                    CURRENT_DATE,'PREPARANDO_ENVIO')
                """).setParameter("pedido",pedido.getId()).executeUpdate();
            em.unwrap(org.hibernate.Session.class).doWork(connection ->
                org.springframework.jdbc.datasource.init.ScriptUtils.executeSqlScript(connection,
                    new org.springframework.core.io.ClassPathResource("db.migracao/V34__compatibilidade_fluxo_devolucoes.SQL")));
            return null;
        });
        var legada = devolucoes.findAllByPedidoId(pedido.getId()).getFirst();
        assertThat(legada.getStatus()).isEqualTo(StatusDevolucaoEnum.PREPARANDO_RETORNO);
        assertThat(legada.getMotivo().getCodigo()).isEqualTo("PRODUTO_DEFEITUOSO");
        assertThat(valor("SELECT motivo FROM DEVOLUCOES WHERE pedido_id="+pedido.getId())).isEqualTo("PRODUTO_DEFEITUOSO");
    }

    @Test
    void cancelamentoAntesEDepoisDoPagamentoRestauraEstoque() {
        Pedido primeiro = criar();
        pedidos.cancelarPedido(primeiro.getId());
        assertThat(pedidos.findById(primeiro.getId()).getStatus()).isEqualTo(StatusEnum.CANCELADO);
        assertThat(((Number)valor("SELECT estoque FROM PRODUTOS WHERE id=9601")).intValue()).isEqualTo(100);
        Pedido segundo = criar();
        pagar(segundo);
        // pedido pago: o cancelamento estorna no Asaas
        when(cobranca.estornarCobranca(any(), any())).thenReturn(new EstornoCobrancaResponseDto(
                "pay", "CONFIRMED", List.of(new EstornoCobrancaResponseDto.Estorno("PENDING", new BigDecimal("98.95"), null))));
        pedidos.cancelarPedido(segundo.getId());
        // cancelado antes do "organizar": nenhum envio foi criado no Melhor Envio
        assertThat(pedidos.findById(segundo.getId()).getPedidoFrete()).isNull();
        assertThat(((Number)valor("SELECT estoque FROM PRODUTOS WHERE id=9601")).intValue()).isEqualTo(100);
    }

    @Test
    void cancelamentoDePedidoPagoEstornaEOEventoDoAsaasConclui() {
        // Arrange: pedido PIX pago (evento de confirmação) e liberado para envio
        Pedido criado = criar();
        pedidos.processarEventoCobranca(criado.getId(), eventoCobranca("PAYMENT_CONFIRMED", pedidos.findById(criado.getId())));
        assertThat(pedidos.findById(criado.getId()).getStatus()).isEqualTo(StatusEnum.PREPARANDO_ENVIO);
        when(cobranca.estornarCobranca(any(), any())).thenReturn(new EstornoCobrancaResponseDto(
                "pay", "CONFIRMED", List.of(new EstornoCobrancaResponseDto.Estorno("PENDING", new BigDecimal("98.95"), null))));

        // Act: cancela (estorno total pedido ao Asaas, ainda em processamento) e chega o evento de estorno
        pedidos.cancelarPedido(criado.getId());
        assertThat(valor("SELECT status FROM ESTORNOS WHERE pagamento_id=(SELECT id FROM PAGAMENTOS WHERE pedido_id="+criado.getId()+")"))
                .isEqualTo("EM_ANDAMENTO");
        estornos.processarEventoEstorno(criado.getId(), traduzir(new EventoCobrancaDto(
                "evt_estorno_"+criado.getId(), "PAYMENT_REFUNDED", LocalDateTime.now(),
                new EventoCobrancaDto.Payment("pay", null, criado.getId().toString()), null)));

        // Assert
        assertThat(pedidos.findById(criado.getId()).getStatus()).isEqualTo(StatusEnum.CANCELADO);
        assertThat(valor("SELECT status FROM PAGAMENTOS WHERE pedido_id="+criado.getId())).isEqualTo("ESTORNADO");
        assertThat(valor("SELECT status FROM ESTORNOS WHERE pagamento_id=(SELECT id FROM PAGAMENTOS WHERE pedido_id="+criado.getId()+")"))
                .isEqualTo("CONCLUIDO");
        assertThat(((Number)valor("SELECT estoque FROM PRODUTOS WHERE id=9601")).intValue()).isEqualTo(100);
    }

    @Test
    void falhaAoCriarOEnvioNoOrganizarMantemPedidoPreparandoEnvio() {
        var pedido = criar();
        pagarEAutorizar(pedido);
        when(envios.criarEnvio(any())).thenThrow(new br.com.fiap.rei_dos_piratas.domain.exceptions.ApiExternaException("Frete indisponivel"));
        assertThatThrownBy(() -> pedidos.organizarPedidosParaEnvio(List.of(pedido.getId())))
                .isInstanceOf(br.com.fiap.rei_dos_piratas.domain.exceptions.ApiExternaException.class);
        var salvo = pedidos.findById(pedido.getId());
        assertThat(salvo.getStatus()).isEqualTo(StatusEnum.PREPARANDO_ENVIO);
        assertThat(salvo.getPedidoFrete()).isNull();
        assertThat(((Number)valor("SELECT estoque FROM PRODUTOS WHERE id=9601")).intValue()).isEqualTo(97);
    }

    @Test
    void organizarPedidoSemNotaAutorizadaNaoCriaEnvio() {
        var pedido = criar();
        pagar(pedido);
        assertThatThrownBy(() -> pedidos.organizarPedidosParaEnvio(List.of(pedido.getId())))
                .isInstanceOf(br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException.class);
        assertThat(pedidos.findById(pedido.getId()).getPedidoFrete()).isNull();
        verify(envios, never()).criarEnvio(any());
    }

    @Test
    void loteAtualizaSomentePedidosComStatusElegivel() {
        var pago = criar();
        pagarEAutorizar(pago);
        var pendente = criar();
        assertThat(pedidos.organizarPedidosParaEnvio(List.of(pago.getId(),pendente.getId()))).isNull();
        assertThat(pedidos.findById(pago.getId()).getStatus()).isEqualTo(StatusEnum.AGUARDANDO_GERACAO_ETIQUETA);
        assertThat(pedidos.findById(pendente.getId()).getStatus()).isEqualTo(StatusEnum.AGUARDANDO_PAGAMENTO);
    }

    void criarCupom(Integer limiteUsos) {
        banco(() -> {
            sql("INSERT INTO CUPONS (id,codigo,alvo_desconto,tipo_desconto,valor,valido_de,valido_ate,limite_usos,"
                    + "ativo,funcionario_id,criado_em) VALUES (9601,'FLUXO10','ITENS','PERCENTUAL',10,"
                    + "TIMESTAMP WITH TIME ZONE '2020-01-01 00:00:00+00',TIMESTAMP WITH TIME ZONE '2099-01-01 00:00:00+00',"
                    + (limiteUsos == null ? "NULL" : limiteUsos) + ",true,1,TIMESTAMP WITH TIME ZONE '2020-01-01 00:00:00+00')");
            return null;
        });
    }

    Pedido comCupom(String codigo) {
        Pedido pedido = novoPedido();
        pedido.setCodigoCupom(codigo);
        return pedido;
    }

    @Test
    void pedidoComCupomCobraOValorLiquidoEOCancelamentoDevolveOUso() {
        criarCupom(null);

        Pedido pedido = pedidos.fazerPedido(comCupom("fluxo10"));

        // 3 x 29,90 = 89,70; 10% = 8,97; frete 10,25
        Pedido gravado = pedidos.findById(pedido.getId());
        assertThat(gravado.getCodigoCupom()).isEqualTo("FLUXO10");
        assertThat(gravado.getDescontoItens()).isEqualByComparingTo("8.97");
        assertThat(gravado.getValorTotal()).isEqualByComparingTo("90.98");
        assertThat(gravado.getPagamento().getValor()).isEqualByComparingTo("90.98");
        assertThat(gravado.getProdutosAdicionados().getFirst().getValorDesconto()).isEqualByComparingTo("8.97");
        assertThat(((Number) valor("SELECT usos FROM CUPONS WHERE id=9601")).intValue()).isEqualTo(1);
        assertThat(((Number) valor("SELECT COUNT(*) FROM USOS_CUPOM WHERE pedido_id=" + pedido.getId()
                + " AND liberado_em IS NULL AND valor_desconto=8.97")).intValue()).isEqualTo(1);

        pedidos.cancelarPedido(pedido.getId());

        assertThat(((Number) valor("SELECT usos FROM CUPONS WHERE id=9601")).intValue()).isZero();
        assertThat(((Number) valor("SELECT COUNT(*) FROM USOS_CUPOM WHERE pedido_id=" + pedido.getId()
                + " AND liberado_em IS NOT NULL")).intValue()).isEqualTo(1);
    }

    @Test
    void cupomEsgotadoRecusaOPedidoSemGravarNemBaixarEstoque() {
        criarCupom(1);
        pedidos.fazerPedido(comCupom("FLUXO10"));

        assertThatThrownBy(() -> pedidos.fazerPedido(comCupom("FLUXO10")))
                .isInstanceOf(br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException.class)
                .hasMessage("O cupom esgotou.");

        assertThat(((Number) valor("SELECT COUNT(*) FROM PEDIDOS WHERE cliente_id=9601")).intValue()).isEqualTo(1);
        assertThat(((Number) valor("SELECT estoque FROM PRODUTOS WHERE id=9601")).intValue()).isEqualTo(97);
        assertThat(((Number) valor("SELECT usos FROM CUPONS WHERE id=9601")).intValue()).isEqualTo(1);
    }

    @Test
    void cupomInexistenteRecusaOPedido() {
        assertThatThrownBy(() -> pedidos.fazerPedido(comCupom("NAOEXISTE")))
                .isInstanceOf(br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException.class)
                .hasMessage("Cupom não encontrado.");
        assertThat(((Number) valor("SELECT COUNT(*) FROM PEDIDOS WHERE cliente_id=9601")).intValue()).isZero();
    }

    @Test
    void falhaDePersistenciaDesfazBaixaDeEstoque() {
        Pedido invalido = novoPedido();
        invalido.getEnderecoEntrega().setId(999999L);
        assertThatThrownBy(() -> pedidos.fazerPedido(invalido)).isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
        assertThat(((Number)valor("SELECT estoque FROM PRODUTOS WHERE id=9601")).intValue()).isEqualTo(100);
        assertThat(((Number)valor("SELECT COUNT(*) FROM PEDIDOS WHERE cliente_id=9601")).intValue()).isZero();
    }

    @Test
    void carrinhoDeveGuardarAQuantidadeAdicionadaEmUmaLinhaSo() {
        Produto produto = banco(() -> produtos.findById(9601L));

        carrinhos.adicionarProduto(new ItemProdutoPedido(produto, 2));
        carrinhos.adicionarProduto(new ItemProdutoPedido(produto, 3));

        var itens = carrinhos.visualizarCarrinho().getProdutosAdicionados();
        assertThat(itens).hasSize(1);
        assertThat(itens.get(0).getQuantidade()).isEqualTo(5);
        assertThat(((Number)valor("SELECT COUNT(*) FROM CARRINHO_PRODUTO WHERE carrinho_id=9601")).intValue()).isEqualTo(1);
        assertThat(((Number)valor("SELECT quantidade FROM CARRINHO_PRODUTO WHERE carrinho_id=9601")).intValue()).isEqualTo(5);
    }

    @Test
    void carrinhoDeveTrocarAQuantidadeETirarOItemComZero() {
        Produto produto = banco(() -> produtos.findById(9601L));
        carrinhos.adicionarProduto(new ItemProdutoPedido(produto, 3));

        carrinhos.alterarQuantidade(9601L, 1);
        assertThat(((Number)valor("SELECT quantidade FROM CARRINHO_PRODUTO WHERE carrinho_id=9601")).intValue()).isEqualTo(1);

        carrinhos.alterarQuantidade(9601L, 0);
        assertThat(((Number)valor("SELECT COUNT(*) FROM CARRINHO_PRODUTO WHERE carrinho_id=9601")).intValue()).isZero();
    }

    @Test
    void carrinhoFinalizaCompraPreservaItensELimpaCarrinho() {
        Produto produto = banco(() -> produtos.findById(9601L));
        carrinhos.adicionarProduto(new ItemProdutoPedido(produto,3));
        assertThat(carrinhos.visualizarCarrinho().getProdutosAdicionados()).hasSize(1);
        Endereco endereco = banco(() -> enderecos.findById(9601L));
        Pedido pedido = carrinhos.finalizarCompra(endereco,1L, br.com.fiap.rei_dos_piratas.domain.Enum.TipoPagamentoEnum.PIX);
        assertThat(pedidos.findById(pedido.getId()).getProdutosAdicionados()).hasSize(1);
        assertThat(((Number)valor("SELECT COUNT(*) FROM CARRINHO_PRODUTO WHERE carrinho_id=9601")).intValue()).isZero();
    }

    @Test
    void devolucaoPorArrependimentoCriaEAprovaNaMesmaTransacao() throws Exception {
        var devolucao = solicitar(entregue(),"ARREPENDIMENTO");
        var salva = devolucoes.findById(devolucao.getId());
        assertThat(salva.getStatus()).isEqualTo(StatusDevolucaoEnum.PREPARANDO_RETORNO);
        assertThat(salva.getPedidoFrete()).isEqualTo(volta);
        assertThat(salva.getAprovada()).isTrue();
    }

    private static AsaasPaymentStatus statusAsaas(
            PagamentoCobrancaRequestDto request) {
        // request nulo: chamada feita pelo próprio when(...) ao trocar o stub em outro teste
        return request != null && request.billingType() == TipoPagamentoEnum.CREDIT_CARD
                ? AsaasPaymentStatus.CONFIRMED
                : AsaasPaymentStatus.PENDING;
    }

    @Test
    void pedidoComCartaoAprovadoChegaAPreparandoEnvioPeloEventoDeConfirmacao() {
        when(cobranca.tokenizarCartao(any())).thenReturn(
                new TokenizacaoCartaoResponseDto("1234","VISA","tok_fluxo"));

        Pedido criado = pedidos.fazerPedido(novoPedido(TipoPagamentoEnum.CREDIT_CARD), cartaoNovo());
        assertThat(pedidos.findById(criado.getId()).getStatus()).isEqualTo(StatusEnum.AGUARDANDO_PAGAMENTO);
        assertThat(valor("SELECT status FROM PAGAMENTOS WHERE pedido_id="+criado.getId())).isEqualTo("CONFIRMADO");
        assertThat(valor("SELECT ultimos_digitos FROM CARTOES_CLIENTE WHERE cliente_id=9601")).isEqualTo("1234");

        pedidos.processarEventoCobranca(criado.getId(), traduzir(new EventoCobrancaDto(
                "evt_fluxo","PAYMENT_CONFIRMED",LocalDateTime.now(),
                new EventoCobrancaDto.Payment("pay_000009601",null,criado.getId().toString()),null)));

        assertThat(pedidos.findById(criado.getId()).getStatus()).isEqualTo(StatusEnum.PREPARANDO_ENVIO);
    }

    @Test
    void confirmacaoDoPagamentoGravaANotaDeVendaEEnviaAoEmissor() {
        Pedido criado = pedidos.fazerPedido(novoPedido(TipoPagamentoEnum.BOLETO));

        pedidos.processarEventoCobranca(criado.getId(), eventoCobranca("PAYMENT_CONFIRMED", pedidos.findById(criado.getId())));

        assertThat(pedidos.findById(criado.getId()).getStatus()).isEqualTo(StatusEnum.PREPARANDO_ENVIO);
        assertThat(valor("SELECT status FROM NOTAS_FISCAIS WHERE pedido_id="+criado.getId())).isEqualTo("PROCESSANDO");
        assertThat((String) valor("SELECT id_documento FROM NOTAS_FISCAIS WHERE pedido_id="+criado.getId())).startsWith("nf_fluxo_");
        assertThat(valor("SELECT chave_idempotencia FROM NOTAS_FISCAIS WHERE pedido_id="+criado.getId()))
                .isEqualTo("nfe-pedido-"+criado.getId());
    }

    @Test
    void confirmacaoDoPagamentoEnviaUmEmailAoClienteComOsItensEOLinkDoPedido() {
        Pedido criado = pedidos.fazerPedido(novoPedido(TipoPagamentoEnum.PIX));

        pagar(criado);
        // Evento seguinte do mesmo pagamento (fora de ordem ou repetido) não reenvia
        pedidos.processarEventoCobranca(criado.getId(), eventoCobranca("PAYMENT_RECEIVED", pedidos.findById(criado.getId())));

        var mensagem = org.mockito.ArgumentCaptor.forClass(br.com.fiap.rei_dos_piratas.domain.gateway.MensagemEmail.class);
        verify(gatewayEmail, times(1)).enviar(mensagem.capture());
        assertThat(mensagem.getValue().destino()).isEqualTo("fluxo@example.com");
        assertThat(mensagem.getValue().assunto()).isEqualTo("Pedido nº " + criado.getId() + " confirmado");
        assertThat(mensagem.getValue().html())
                .contains("Produto Fluxo Completo")
                .contains("https://loja.rei-dos-piratas.test/web/conta/pedidos/" + criado.getId())
                .contains("PIX");
        assertThat(valor("SELECT COUNT(*) FROM EMAILS WHERE pedido_id=" + criado.getId()
                + " AND tipo='CONFIRMACAO_PEDIDO' AND data_envio IS NOT NULL")).isEqualTo(1L);
    }

    @Test
    void autorizacaoDaNotaEnviaUmEmailComODanfeAnexado() {
        when(nfe.baixarDanfe(any())).thenReturn("%PDF-1.4".getBytes());
        Pedido criado = pedidos.fazerPedido(novoPedido(TipoPagamentoEnum.PIX));
        pagar(criado);

        autorizarNota(criado);
        // Nova consulta da nota já autorizada não reenvia
        notasFiscais.atualizarSituacao(criado.getId());

        var mensagens = org.mockito.ArgumentCaptor.forClass(br.com.fiap.rei_dos_piratas.domain.gateway.MensagemEmail.class);
        verify(gatewayEmail, times(2)).enviar(mensagens.capture());
        var mensagemDaNota = mensagens.getAllValues().get(1);
        assertThat(mensagemDaNota.assunto()).isEqualTo("Nota fiscal do pedido nº " + criado.getId());
        assertThat(mensagemDaNota.html()).contains("35261145920661000173550010000001231000001234");
        assertThat(mensagemDaNota.anexos()).singleElement().satisfies(anexo -> {
            assertThat(anexo.nomeArquivo()).isEqualTo("nota-fiscal-pedido-" + criado.getId() + ".pdf");
            assertThat(anexo.tipoConteudo()).isEqualTo("application/pdf");
        });
        assertThat(valor("SELECT COUNT(*) FROM EMAILS WHERE pedido_id=" + criado.getId()
                + " AND tipo='NOTA_FISCAL' AND anexo = true AND data_envio IS NOT NULL")).isEqualTo(1L);
    }

    @Test
    void postagemEEntregaPeloWebhookEnviamUmEmailCadaAoCliente() throws Exception {
        Pedido pedido = criar();
        pagarEAutorizar(pedido);
        pedidos.organizarPedidosParaEnvio(List.of(pedido.getId()));

        evento(ida, "order.posted");
        evento(ida, "order.posted");      // repetido: não reenvia
        evento(ida, "order.delivered");
        evento(ida, "order.delivered");   // repetido: não reenvia

        var mensagens = org.mockito.ArgumentCaptor.forClass(br.com.fiap.rei_dos_piratas.domain.gateway.MensagemEmail.class);
        verify(gatewayEmail, atLeastOnce()).enviar(mensagens.capture());
        var enviado = mensagens.getAllValues().stream()
                .filter(m -> m.assunto().equals("Pedido nº " + pedido.getId() + " enviado")).toList();
        var entregue = mensagens.getAllValues().stream()
                .filter(m -> m.assunto().equals("Pedido nº " + pedido.getId() + " entregue")).toList();
        assertThat(enviado).singleElement().satisfies(m -> assertThat(m.html()).contains("TRACK123"));
        assertThat(entregue).singleElement().satisfies(m -> assertThat(m.html())
                .contains(LocalDate.now(ZoneId.of("America/Sao_Paulo"))
                        .format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"))));
        assertThat(valor("SELECT COUNT(*) FROM EMAILS WHERE pedido_id=" + pedido.getId()
                + " AND tipo IN ('ACOMPANHAMENTO_PEDIDO','ENTREGA_PEDIDO') AND data_envio IS NOT NULL")).isEqualTo(2L);
    }

    @Test
    void cancelamentoDoPedidoPagoEnviaEmailComOValorEstornado() {
        when(cobranca.estornarCobranca(any(), any())).thenReturn(new EstornoCobrancaResponseDto(
                "pay", "CONFIRMED", List.of(new EstornoCobrancaResponseDto.Estorno("PENDING", new BigDecimal("99.95"), null))));
        Pedido criado = criar();
        pagar(criado);

        pedidos.cancelarPedido(criado.getId());

        var mensagens = org.mockito.ArgumentCaptor.forClass(br.com.fiap.rei_dos_piratas.domain.gateway.MensagemEmail.class);
        verify(gatewayEmail, atLeastOnce()).enviar(mensagens.capture());
        assertThat(mensagens.getAllValues().stream()
                .filter(m -> m.assunto().equals("Pedido nº " + criado.getId() + " cancelado")).toList())
                .singleElement().satisfies(m -> assertThat(m.html()).contains("99,95"));
        assertThat(valor("SELECT COUNT(*) FROM EMAILS WHERE pedido_id=" + criado.getId()
                + " AND tipo='CANCELAMENTO_PEDIDO' AND data_envio IS NOT NULL")).isEqualTo(1L);
    }

    @Test
    void cobrancaVencidaCancelaOPedidoEAvisaOClienteComOMotivo() {
        Pedido criado = criar();

        pedidos.processarEventoCobranca(criado.getId(), eventoCobranca("PAYMENT_OVERDUE", pedidos.findById(criado.getId())));
        // Evento repetido não reenvia
        pedidos.processarEventoCobranca(criado.getId(), eventoCobranca("PAYMENT_OVERDUE", pedidos.findById(criado.getId())));

        var mensagem = org.mockito.ArgumentCaptor.forClass(br.com.fiap.rei_dos_piratas.domain.gateway.MensagemEmail.class);
        verify(gatewayEmail, times(1)).enviar(mensagem.capture());
        assertThat(mensagem.getValue().assunto()).isEqualTo("Pedido nº " + criado.getId() + " cancelado");
        assertThat(mensagem.getValue().html()).contains("O prazo para pagamento terminou");
        assertThat(valor("SELECT COUNT(*) FROM EMAILS WHERE pedido_id=" + criado.getId()
                + " AND tipo='CANCELAMENTO_PEDIDO' AND data_envio IS NOT NULL")).isEqualTo(1L);
    }

    @Test
    void solicitacaoEConclusaoDaDevolucaoEnviamUmEmailCadaAoCliente() throws Exception {
        when(cobranca.estornarCobranca(any(), any())).thenReturn(new EstornoCobrancaResponseDto(
                "pay", "CONFIRMED", List.of(new EstornoCobrancaResponseDto.Estorno("PENDING", new BigDecimal("29.90"), null))));
        Pedido entregue = entregue();

        Devolucao devolucao = solicitar(entregue, "PRODUTO_DEFEITUOSO");
        devolucoes.aprovarDevolucao(devolucao.getId());
        devolucoes.organizarDevolucoesParaEnvio(List.of(devolucao.getId()));
        evento(volta, "order.posted");
        evento(volta, "order.delivered");
        devolucoes.concluirDevolucao(devolucao.getId(), false);

        var mensagens = org.mockito.ArgumentCaptor.forClass(br.com.fiap.rei_dos_piratas.domain.gateway.MensagemEmail.class);
        verify(gatewayEmail, atLeastOnce()).enviar(mensagens.capture());
        assertThat(mensagens.getAllValues().stream()
                .filter(m -> m.assunto().equals("Devolução nº " + devolucao.getId() + " recebida")).toList())
                .singleElement().satisfies(m -> assertThat(m.html())
                        .contains("Produto Fluxo Completo")
                        .contains("https://loja.rei-dos-piratas.test/web/conta/pedidos/" + entregue.getId()));
        assertThat(mensagens.getAllValues().stream()
                .filter(m -> m.assunto().equals("Devolução nº " + devolucao.getId() + " concluída")).toList())
                .singleElement().satisfies(m -> assertThat(m.html()).contains("29,90"));
        assertThat(valor("SELECT COUNT(*) FROM EMAILS WHERE pedido_id=" + entregue.getId()
                + " AND tipo IN ('DEVOLUCAO','CONFIRMACAO_DEVOLUCAO') AND data_envio IS NOT NULL")).isEqualTo(2L);
    }

    @Test
    void falhaNoEnvioDoEmailNaoDesfazOPagamento() {
        doThrow(new br.com.fiap.rei_dos_piratas.domain.exceptions.EnvioEmailException("SMTP indisponível"))
                .when(gatewayEmail).enviar(any());
        Pedido criado = pedidos.fazerPedido(novoPedido(TipoPagamentoEnum.PIX));

        assertThatCode(() -> pagar(criado)).doesNotThrowAnyException();

        assertThat(pedidos.findById(criado.getId()).getStatus()).isEqualTo(StatusEnum.PREPARANDO_ENVIO);
        assertThat(valor("SELECT COUNT(*) FROM EMAILS WHERE pedido_id=" + criado.getId() + " AND data_envio IS NULL"))
                .isEqualTo(1L);
    }

    @Test
    void emissorSemRespostaNaoDesfazOPagamentoEANotaFicaAguardandoEmissao() {
        when(nfe.emitir(any())).thenThrow(new br.com.fiap.rei_dos_piratas.domain.exceptions.NotaFiscalSemRespostaException("sem resposta"));
        Pedido criado = pedidos.fazerPedido(novoPedido(TipoPagamentoEnum.BOLETO));

        pedidos.processarEventoCobranca(criado.getId(), eventoCobranca("PAYMENT_CONFIRMED", pedidos.findById(criado.getId())));

        assertThat(pedidos.findById(criado.getId()).getStatus()).isEqualTo(StatusEnum.PREPARANDO_ENVIO);
        assertThat(valor("SELECT status FROM NOTAS_FISCAIS WHERE pedido_id="+criado.getId())).isEqualTo("SOLICITADA");
        assertThat(valor("SELECT COUNT(*) FROM NOTAS_FISCAIS WHERE pedido_id="+criado.getId()+" AND id_documento IS NULL"))
                .isEqualTo(1L);
    }

    @Test
    void eventoRepetidoDepoisDaFalhaReenviaAMesmaNota() {
        when(nfe.emitir(any()))
                .thenThrow(new br.com.fiap.rei_dos_piratas.domain.exceptions.NotaFiscalSemRespostaException("sem resposta"))
                .thenReturn(new br.com.fiap.rei_dos_piratas.domain.gateway.NotaFiscalAceita(
                        "nf_fluxo_reenvio", br.com.fiap.rei_dos_piratas.domain.Enum.StatusNotaFiscalEnum.PROCESSANDO));
        Pedido criado = pedidos.fazerPedido(novoPedido(TipoPagamentoEnum.BOLETO));

        pedidos.processarEventoCobranca(criado.getId(), eventoCobranca("PAYMENT_CONFIRMED", pedidos.findById(criado.getId())));
        pedidos.processarEventoCobranca(criado.getId(), eventoCobranca("PAYMENT_RECEIVED", pedidos.findById(criado.getId())));

        assertThat(valor("SELECT COUNT(*) FROM NOTAS_FISCAIS WHERE pedido_id="+criado.getId())).isEqualTo(1L);
        assertThat(valor("SELECT id_documento FROM NOTAS_FISCAIS WHERE pedido_id="+criado.getId())).isEqualTo("nf_fluxo_reenvio");
    }

    @Test
    void consultaDaNotaAutorizadaGravaOsDadosEGuardaOXmlNoBucketDeNotas() {
        Pedido criado = criar();
        pagar(criado);
        // a consulta não cria envio: isso fica para o "organizar"
        String chave = "35261145920661000173550010000001231000001234";
        when(nfe.consultar(any())).thenAnswer(inv -> new br.com.fiap.rei_dos_piratas.domain.gateway.SituacaoNotaFiscal(
                inv.getArgument(0), br.com.fiap.rei_dos_piratas.domain.Enum.StatusNotaFiscalEnum.AUTORIZADA,
                123, 1, chave, "135260000000001", null, null));
        when(nfe.baixarXml(any())).thenReturn("<nfeProc/>".getBytes());

        notasFiscais.atualizarSituacao(criado.getId());

        String nota = "FROM NOTAS_FISCAIS WHERE pedido_id=" + criado.getId();
        assertThat(valor("SELECT status " + nota)).isEqualTo("AUTORIZADA");
        assertThat(valor("SELECT chave_acesso " + nota)).isEqualTo(chave);
        assertThat((String) valor("SELECT chave_xml " + nota)).endsWith("/" + chave + ".xml");
        verify(s3).upload(eq("bucket-notas-teste"), org.mockito.ArgumentMatchers.endsWith(chave + ".xml"), any(), any());
        // o JSON do pedido passa a mostrar a chave de acesso
        assertThat(pedidos.findById(criado.getId()).getNotaFiscal().autorizada()).isTrue();
    }

    @Test
    void notaQueNaoFoiCanceladaComOPedidoApareceNaListaESaiDepoisDaNovaTentativa() {
        Pedido criado = criar();
        pagarEAutorizar(criado);
        when(cobranca.estornarCobranca(any(), any())).thenReturn(new EstornoCobrancaResponseDto(
                "pay", "CONFIRMED", List.of(new EstornoCobrancaResponseDto.Estorno("PENDING", new BigDecimal("98.95"), null))));
        when(nfe.cancelar(any(), any()))
                .thenThrow(new br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException("Prazo de cancelamento expirado"))
                .thenAnswer(inv -> new br.com.fiap.rei_dos_piratas.domain.gateway.NotaFiscalCancelada(
                        inv.getArgument(0), br.com.fiap.rei_dos_piratas.domain.Enum.StatusNotaFiscalEnum.CANCELADA));

        pedidos.cancelarPedido(criado.getId());

        assertThat(pedidos.findById(criado.getId()).getStatus()).isEqualTo(StatusEnum.CANCELADO);
        assertThat(notasFiscais.listarPedidosComNotaACancelar()).extracting(Pedido::getId).containsExactly(criado.getId());

        notasFiscais.cancelarNotaDePedidoCancelado(criado.getId());

        assertThat(valor("SELECT status FROM NOTAS_FISCAIS WHERE pedido_id=" + criado.getId())).isEqualTo("CANCELADA");
        assertThat(notasFiscais.listarPedidosComNotaACancelar()).isEmpty();
    }

    @Test
    void eventoDeAutorizacaoDaSysveloxAutorizaANotaUmaVezSo() {
        Pedido criado = criar();
        pagar(criado);
        String documento = (String) valor("SELECT id_documento FROM NOTAS_FISCAIS WHERE pedido_id=" + criado.getId());
        String chave = "35261145920661000173550010000001231000001234";
        when(nfe.baixarXml(any())).thenReturn("<nfeProc/>".getBytes());
        // Corpo como chega da fila, passando pelo mesmo tradutor do listener
        var dto = new br.com.fiap.rei_dos_piratas.infrastructure.external_interface.feign.sysvelox.dto.EventoNfeDto(
                "nfe.authorized", documento, "emp_1", 123, 1, chave, "135260000000001", null, null);
        var evento = new br.com.fiap.rei_dos_piratas.infrastructure.external_interface.feign.sysvelox.TradutorEventoSysvelox()
                .traduzir(dto).orElseThrow();

        eventosNfe.processarEvento(evento, "{}");
        eventosNfe.processarEvento(evento, "{}");

        String nota = "FROM NOTAS_FISCAIS WHERE pedido_id=" + criado.getId();
        assertThat(valor("SELECT status " + nota)).isEqualTo("AUTORIZADA");
        assertThat(valor("SELECT chave_acesso " + nota)).isEqualTo(chave);
        assertThat((String) valor("SELECT chave_xml " + nota)).endsWith(chave + ".xml");
        assertThat(valor("SELECT COUNT(*) FROM EVENTOS_EXTERNOS WHERE origem='SYSVELOX'")).isEqualTo(1L);
        assertThat(valor("SELECT status_processamento FROM EVENTOS_EXTERNOS WHERE origem='SYSVELOX'")).isEqualTo("PROCESSADO");
        // a entrega repetida não baixa o XML de novo
        verify(nfe, times(1)).baixarXml(any());
    }

    /** Evento como chega do Asaas, passando pelo mesmo tradutor do listener. */
    br.com.fiap.rei_dos_piratas.domain.entity.EventoPagamento traduzir(EventoCobrancaDto evento) {
        return new TradutorEventoAsaas().traduzir(evento).orElseThrow();
    }

    br.com.fiap.rei_dos_piratas.domain.entity.EventoPagamento eventoCobranca(String nome, Pedido pedido) {
        return traduzir(new EventoCobrancaDto(
                "evt_"+nome+"_"+pedido.getId(),nome,LocalDateTime.now(),
                new EventoCobrancaDto.Payment(
                        pedido.getPagamento().getIdCobranca(),null,pedido.getId().toString()),null));
    }

    @Test
    void pedidoComBoletoGuardaUrlEVencimentoEChegaAPreparandoEnvioPeloEventoDeConfirmacao() {
        Pedido criado = pedidos.fazerPedido(novoPedido(TipoPagamentoEnum.BOLETO));

        Pedido salvo = pedidos.findById(criado.getId());
        assertThat(salvo.getStatus()).isEqualTo(StatusEnum.AGUARDANDO_PAGAMENTO);
        assertThat(salvo.getPagamento().getStatus()).isEqualTo(br.com.fiap.rei_dos_piratas.domain.Enum.StatusPagamentoEnum.PENDENTE);
        assertThat(salvo.getPagamento().getUrlBoleto()).startsWith("https://sandbox.asaas.com/b/pdf/");
        assertThat(salvo.getPagamento().getDataVencimento()).isEqualTo(LocalDate.now(ZoneId.of("America/Sao_Paulo")).plusDays(3));

        pedidos.processarEventoCobranca(criado.getId(), eventoCobranca("PAYMENT_CONFIRMED", salvo));

        assertThat(pedidos.findById(criado.getId()).getStatus()).isEqualTo(StatusEnum.PREPARANDO_ENVIO);
    }

    @Test
    void boletoVencidoCancelaPedidoERestauraEstoque() {
        Pedido criado = pedidos.fazerPedido(novoPedido(TipoPagamentoEnum.BOLETO));
        assertThat(((Number)valor("SELECT estoque FROM PRODUTOS WHERE id=9601")).intValue()).isEqualTo(97);

        pedidos.processarEventoCobranca(criado.getId(), eventoCobranca("PAYMENT_OVERDUE", pedidos.findById(criado.getId())));

        assertThat(pedidos.findById(criado.getId()).getStatus()).isEqualTo(StatusEnum.CANCELADO);
        assertThat(valor("SELECT status FROM PAGAMENTOS WHERE pedido_id="+criado.getId())).isEqualTo("CANCELADO");
        assertThat(((Number)valor("SELECT estoque FROM PRODUTOS WHERE id=9601")).intValue()).isEqualTo(100);
    }

    @Test
    void pedidoComCartaoRecusadoFicaCanceladoComEstoqueRestauradoEPagamentoRecusado() {
        when(cobranca.tokenizarCartao(any())).thenReturn(
                new TokenizacaoCartaoResponseDto("1234","VISA","tok_fluxo"));
        when(cobranca.criarNovaCobranca(any())).thenThrow(
                new br.com.fiap.rei_dos_piratas.domain.exceptions.PagamentoRecusadoException("Transacao nao autorizada"));

        assertThatThrownBy(() -> pedidos.fazerPedido(novoPedido(TipoPagamentoEnum.CREDIT_CARD), cartaoNovo()))
                .isInstanceOf(br.com.fiap.rei_dos_piratas.domain.exceptions.PagamentoRecusadoException.class);

        assertThat(valor("SELECT status FROM PEDIDOS WHERE cliente_id=9601")).isEqualTo("CANCELADO");
        assertThat(((Number)valor("SELECT estoque FROM PRODUTOS WHERE id=9601")).intValue()).isEqualTo(100);
        assertThat(valor("SELECT status FROM PAGAMENTOS WHERE pedido_id=(SELECT id FROM PEDIDOS WHERE cliente_id=9601)")).isEqualTo("RECUSADO");
    }

    @Test
    void cartaoSemRespostaDoAsaasFicaPendenteGravadoForaDeTransacaoEOEventoCompletaACobranca() {
        when(cobranca.tokenizarCartao(any())).thenReturn(new TokenizacaoCartaoResponseDto("1234","VISA","tok_fluxo"));
        List<Boolean> cobrouDentroDeTransacao = new ArrayList<>();
        when(cobranca.criarNovaCobranca(any())).thenAnswer(inv -> {
            cobrouDentroDeTransacao.add(org.springframework.transaction.support.TransactionSynchronizationManager.isActualTransactionActive());
            throw new feign.RetryableException(-1, "Read timed out", feign.Request.HttpMethod.POST, (Long) null,
                    feign.Request.create(feign.Request.HttpMethod.POST, "http://asaas/v3/payments/", Map.of(), null,
                            java.nio.charset.StandardCharsets.UTF_8, null));
        });

        Pedido criado = pedidos.fazerPedido(novoPedido(TipoPagamentoEnum.CREDIT_CARD), cartaoNovo());

        // Cobrança chamada uma vez, sem transação aberta; pedido gravado e pendente
        assertThat(cobrouDentroDeTransacao).containsExactly(false);
        assertThat(valor("SELECT status FROM PEDIDOS WHERE id="+criado.getId())).isEqualTo("AGUARDANDO_PAGAMENTO");
        assertThat(valor("SELECT status FROM PAGAMENTOS WHERE pedido_id="+criado.getId())).isEqualTo("PENDENTE");
        assertThat(valor("SELECT id_cobranca FROM PAGAMENTOS WHERE pedido_id="+criado.getId())).isNull();

        pedidos.processarEventoCobranca(criado.getId(), traduzir(new EventoCobrancaDto(
                "evt_sem_resposta","PAYMENT_CONFIRMED",LocalDateTime.now(),
                new EventoCobrancaDto.Payment("pay_sem_resposta",null,criado.getId().toString()),null)));

        assertThat(pedidos.findById(criado.getId()).getStatus()).isEqualTo(StatusEnum.PREPARANDO_ENVIO);
        assertThat(valor("SELECT id_cobranca FROM PAGAMENTOS WHERE pedido_id="+criado.getId())).isEqualTo("pay_sem_resposta");
        assertThat(valor("SELECT status FROM PAGAMENTOS WHERE pedido_id="+criado.getId())).isEqualTo("CONFIRMADO");
    }

    @ParameterizedTest
    @EnumSource(StatusEnum.class)
    void todosStatusDePedidoPersistemEFiltram(StatusEnum status) {
        var pedido = criar();
        pedido.setStatus(status);
        pedidoRepo.update(pedido);
        assertThat(pedidos.findById(pedido.getId()).getStatus()).isEqualTo(status);
        assertThat(pedidos.findAllByStatus(0,10,status).pageItems()).extracting(Pedido::getId).contains(pedido.getId());
        assertThat(pedidoRepo.findByIdsAndStatus(List.of(pedido.getId()),status)).hasSize(1);
    }

    @ParameterizedTest
    @EnumSource(StatusDevolucaoEnum.class)
    void todosStatusDeDevolucaoPersistemEFiltram(StatusDevolucaoEnum status) throws Exception {
        var devolucao = solicitar(entregue(),"PRODUTO_DEFEITUOSO");
        devolucao.setStatus(status);
        devolucaoRepo.update(devolucao);
        assertThat(devolucoes.findById(devolucao.getId()).getStatus()).isEqualTo(status);
        assertThat(devolucoes.findAllByStatus(0,10,status).pageItems()).extracting(Devolucao::getId).contains(devolucao.getId());
        assertThat(devolucaoRepo.findByIdsAndStatus(List.of(devolucao.getId()),status)).hasSize(1);
    }

    // ---- Estoque com mudanças ao mesmo tempo ----

    int estoque() { return ((Number) valor("SELECT estoque FROM PRODUTOS WHERE id=9601")).intValue(); }
    void estoqueInicial(int quantidade) {
        banco(() -> { sql("UPDATE PRODUTOS SET estoque=" + quantidade + " WHERE id=9601"); return null; });
    }

    @Test
    void doisPedidosMontadosAntesDaBaixaNaoVendemAMesmaUnidade() {
        estoqueInicial(3);
        // Os dois clientes leram o produto com 3 unidades; cada pedido leva as 3
        Pedido primeiro = novoPedido();
        Pedido segundo = novoPedido();

        pedidos.fazerPedido(primeiro);

        assertThatThrownBy(() -> pedidos.fazerPedido(segundo))
                .isInstanceOf(br.com.fiap.rei_dos_piratas.domain.exceptions.EstoqueInsuficienteException.class);
        assertThat(estoque()).isZero();
        assertThat(((Number) valor("SELECT COUNT(*) FROM PEDIDOS WHERE cliente_id=9601")).intValue()).isEqualTo(1);
    }

    @Test
    void vendaNaoDesfazAMudancaDePrecoFeitaDepoisQueOPedidoLeuOProduto() {
        Pedido pedido = novoPedido();
        banco(() -> { sql("UPDATE PRODUTOS SET preco=35.00 WHERE id=9601"); return null; });

        pedidos.fazerPedido(pedido);

        assertThat((BigDecimal) valor("SELECT preco FROM PRODUTOS WHERE id=9601")).isEqualByComparingTo("35.00");
        assertThat(estoque()).isEqualTo(97);
    }

    @Test
    void salvarOFormularioDoProdutoNaoDesfazVendaFeitaEnquantoEleEstavaAberto() {
        var aberto = banco(() -> produtos.findById(9601L));
        criar();

        aberto.setPreco(new BigDecimal("31.00"));
        var salvo = produtos.update(aberto);

        assertThat(estoque()).isEqualTo(97);
        assertThat(salvo.getEstoque()).isEqualTo(97);
        assertThat((BigDecimal) valor("SELECT preco FROM PRODUTOS WHERE id=9601")).isEqualByComparingTo("31.00");
    }

    @Test
    void mesmoProdutoEmDuasLinhasBaixaASomaDasLinhas() {
        Pedido pedido = banco(() -> new Pedido(clientes.findById(9601L), enderecos.findById(9601L),
                List.of(new ItemProdutoPedido(produtos.findById(9601L), 3), new ItemProdutoPedido(produtos.findById(9601L), 2)),
                1L, TipoPagamentoEnum.PIX));

        Pedido criado = pedidos.fazerPedido(pedido);
        assertThat(estoque()).isEqualTo(95);

        pedidos.cancelarPedido(criado.getId());
        assertThat(estoque()).isEqualTo(100);
    }

    /** Histórico do produto, na ordem: "ORIGEM quantidade=resultante". */
    @SuppressWarnings("unchecked")
    List<String> historico() {
        return banco(() -> ((List<Object[]>) em.createNativeQuery("SELECT origem, quantidade, estoque_resultante "
                + "FROM MOVIMENTACOES_ESTOQUE WHERE produto_id=9601 ORDER BY id").getResultList())).stream()
                .map(linha -> linha[0] + " " + linha[1] + "=" + linha[2]).toList();
    }

    @Test
    void vendaECancelamentoEntramNoHistoricoComOPedido() {
        Pedido pedido = criar();
        pedidos.cancelarPedido(pedido.getId());

        assertThat(historico()).containsExactly("VENDA -3=97", "CANCELAMENTO 3=100");
        assertThat(valor("SELECT COUNT(*) FROM MOVIMENTACOES_ESTOQUE WHERE pedido_id=" + pedido.getId())).isEqualTo(2L);
    }

    @Test
    void pedidoDesfeitoNaoDeixaHistorico() {
        estoqueInicial(3);
        criar();
        Pedido semEstoque = novoPedido();

        assertThatThrownBy(() -> pedidos.fazerPedido(semEstoque)).isInstanceOf(RuntimeException.class);

        assertThat(historico()).containsExactly("VENDA -3=0");
    }

    Devolucao devolucaoRecebida() throws Exception {
        when(cobranca.estornarCobranca(any(), any())).thenReturn(new EstornoCobrancaResponseDto(
                "pay", "CONFIRMED", List.of(new EstornoCobrancaResponseDto.Estorno("PENDING", new BigDecimal("29.90"), null))));
        Devolucao devolucao = solicitar(entregue(), "PRODUTO_DEFEITUOSO");
        devolucoes.aprovarDevolucao(devolucao.getId());
        devolucoes.organizarDevolucoesParaEnvio(List.of(devolucao.getId()));
        evento(volta, "order.posted");
        evento(volta, "order.delivered");
        funcionarioLogado();
        return devolucao;
    }

    @Test
    void devolucaoConcluidaVoltaAoEstoqueUmaVezQuandoOFuncionarioEscolhe() throws Exception {
        Devolucao devolucao = devolucaoRecebida();

        devolucoes.concluirDevolucao(devolucao.getId(), true);
        assertThat(estoque()).isEqualTo(98);
        assertThat(historico()).containsExactly("VENDA -3=97", "DEVOLUCAO 1=98");

        assertThatThrownBy(() -> devolucoes.concluirDevolucao(devolucao.getId(), true)).isInstanceOf(RuntimeException.class);
        assertThat(estoque()).isEqualTo(98);
    }

    @Test
    void devolucaoDeItemDanificadoNaoVoltaAoEstoque() throws Exception {
        devolucoes.concluirDevolucao(devolucaoRecebida().getId(), false);

        assertThat(estoque()).isEqualTo(97);
        assertThat(historico()).containsExactly("VENDA -3=97");
    }

    // ---- Asaas fora da transação (PIX e boleto) ----

    static boolean emTransacao() {
        return org.springframework.transaction.support.TransactionSynchronizationManager.isActualTransactionActive();
    }

    /** O dublê do Asaas responde como no preparar(), anotando se havia transação aberta em cada chamada. */
    List<Boolean> anotarTransacoesNoAsaas() {
        List<Boolean> transacoes = Collections.synchronizedList(new ArrayList<>());
        var cliente = cobranca.criarNovoCliente(null);
        when(cobranca.criarNovoCliente(any())).thenAnswer(inv -> { transacoes.add(emTransacao()); return cliente; });
        // doAnswer: reprogramar com when(...) chamaria o dublê anterior
        doAnswer(inv -> { transacoes.add(emTransacao()); return cobrancaPendente("pay_fora_tx"); })
                .when(cobranca).criarNovaCobranca(any());
        return transacoes;
    }

    PagamentoCobrancaResponseDto cobrancaPendente(String id) {
        return new PagamentoCobrancaResponseDto(null,id,null,null,null,null,null,new BigDecimal("98.95"),
                null,null,null,null,null,AsaasPaymentStatus.PENDING,null,null,null,null,null,null,null,null,
                null,null,null,null,null,null,null,"https://sandbox.asaas.com/b/pdf/"+id,null,null);
    }

    feign.RetryableException semResposta() {
        return new feign.RetryableException(-1, "Read timed out", feign.Request.HttpMethod.POST, (Long) null,
                feign.Request.create(feign.Request.HttpMethod.POST, "http://asaas/v3/payments/", Map.of(), null,
                        java.nio.charset.StandardCharsets.UTF_8, null));
    }

    @ParameterizedTest
    @EnumSource(value = TipoPagamentoEnum.class, names = {"PIX", "BOLETO"})
    void cadastroECobrancaNoAsaasRodamSemTransacao(TipoPagamentoEnum tipo) {
        List<Boolean> transacoes = anotarTransacoesNoAsaas();

        Pedido criado = pedidos.fazerPedido(novoPedido(tipo));

        assertThat(transacoes).containsExactly(false, false);
        assertThat(valor("SELECT id_cobranca FROM PAGAMENTOS WHERE pedido_id=" + criado.getId())).isEqualTo("pay_fora_tx");
        assertThat(banco(() -> clientes.findById(9601L)).getIdCobranca()).isEqualTo("cus_000009601");
    }

    @Test
    void carrinhoFinalizaSemTransacaoNoAsaas() {
        carrinhos.adicionarProduto(new ItemProdutoPedido(banco(() -> produtos.findById(9601L)), 3));
        List<Boolean> transacoes = anotarTransacoesNoAsaas();

        carrinhos.finalizarCompra(banco(() -> enderecos.findById(9601L)), 1L, TipoPagamentoEnum.PIX);

        assertThat(transacoes).containsExactly(false, false);
        assertThat(((Number) valor("SELECT COUNT(*) FROM CARRINHO_PRODUTO WHERE carrinho_id=9601")).intValue()).isZero();
    }

    @Test
    void carrinhoComErroNoAsaasMantemOsItensEDevolveEstoqueECupom() {
        criarCupom(null);
        carrinhos.adicionarProduto(new ItemProdutoPedido(banco(() -> produtos.findById(9601L)), 3));
        when(cobranca.criarNovaCobranca(any())).thenThrow(
                new br.com.fiap.rei_dos_piratas.domain.exceptions.ApiExternaException("Erro no Asaas"));

        assertThatThrownBy(() -> carrinhos.finalizarCompra(banco(() -> enderecos.findById(9601L)), 1L, TipoPagamentoEnum.PIX, "FLUXO10"))
                .isInstanceOf(br.com.fiap.rei_dos_piratas.domain.exceptions.ApiExternaException.class);

        assertThat(((Number) valor("SELECT COUNT(*) FROM CARRINHO_PRODUTO WHERE carrinho_id=9601")).intValue()).isEqualTo(1);
        assertThat(((Number) valor("SELECT COUNT(*) FROM PEDIDOS WHERE cliente_id=9601 AND status='CANCELADO'")).intValue()).isEqualTo(1);
        assertThat(estoque()).isEqualTo(100);
        assertThat(((Number) valor("SELECT usos FROM CUPONS WHERE id=9601")).intValue()).isZero();
        assertThat(historico()).containsExactly("VENDA -3=97", "CANCELAMENTO 3=100");
    }

    @Test
    void boletoSemRespostaFicaPendenteEARotinaEncontraACobranca() {
        doThrow(semResposta()).when(cobranca).criarNovaCobranca(any());

        Pedido criado = pedidos.fazerPedido(novoPedido(TipoPagamentoEnum.BOLETO));

        assertThat(estoque()).isEqualTo(97);
        Pagamento pendente = pedidos.findById(criado.getId()).getPagamento();
        assertThat(pendente.getIdCobranca()).isNull();
        assertThat(pendente.getDataVencimento()).isEqualTo(LocalDate.now(ZoneId.of("America/Sao_Paulo")).plusDays(3));

        when(cobranca.listarCobrancasPorReferencia(criado.getId().toString())).thenReturn(new ListaCobrancasResponseDto(false,
                List.of(new ListaCobrancasResponseDto.Item("pay_achada", "PENDING", criado.getId().toString(), false))));
        pedidos.expirarPedidosSemCobranca(LocalDateTime.now().plusMinutes(1));

        assertThat(pedidos.findById(criado.getId()).getPagamento().getIdCobranca()).isEqualTo("pay_achada");
        assertThat(pedidos.findById(criado.getId()).getStatus()).isEqualTo(StatusEnum.AGUARDANDO_PAGAMENTO);
    }

    @Test
    void pagamentoQueChegaAntesDoRegistroDaCobrancaNaoERebaixado() {
        doAnswer(inv -> {
            // Outra thread, como o listener: o evento chega antes de a resposta da cobrança voltar
            PagamentoCobrancaRequestDto requisicao = inv.getArgument(0);
            Long id = Long.valueOf(requisicao.externalReference());
            var evento = traduzir(new EventoCobrancaDto("evt_antes","PAYMENT_RECEIVED",LocalDateTime.now(),
                    new EventoCobrancaDto.Payment("pay_antes",null,id.toString()),null));
            java.util.concurrent.CompletableFuture.runAsync(() -> pedidos.processarEventoCobranca(id, evento))
                    .get(20, java.util.concurrent.TimeUnit.SECONDS);
            return cobrancaPendente("pay_antes");
        }).when(cobranca).criarNovaCobranca(any());

        Pedido criado = pedidos.fazerPedido(novoPedido(TipoPagamentoEnum.PIX));

        Pedido salvo = pedidos.findById(criado.getId());
        assertThat(salvo.getStatus()).isEqualTo(StatusEnum.PREPARANDO_ENVIO);
        assertThat(salvo.getPagamento().getStatus()).isEqualTo(StatusPagamentoEnum.RECEBIDO);
        assertThat(salvo.getPagamento().getIdCobranca()).isEqualTo("pay_antes");
        assertThat(salvo.getNotaFiscal()).isNotNull();
    }

    @Test
    void outraCompraDoMesmoProdutoConcluiEnquantoAPrimeiraEsperaOAsaas() throws Exception {
        criar(); // cadastra o cliente no Asaas
        var primeiraNoAsaas = new java.util.concurrent.CountDownLatch(1);
        var liberarPrimeira = new java.util.concurrent.CountDownLatch(1);
        var chamadas = new java.util.concurrent.atomic.AtomicInteger();
        doAnswer(inv -> {
            int n = chamadas.incrementAndGet();
            if (n == 1) {
                primeiraNoAsaas.countDown();
                liberarPrimeira.await(20, java.util.concurrent.TimeUnit.SECONDS);
            }
            return cobrancaPendente("pay_fila_" + n);
        }).when(cobranca).criarNovaCobranca(any());
        Pedido primeiro = novoPedido();
        Pedido segundo = novoPedido();
        try (var executor = java.util.concurrent.Executors.newSingleThreadExecutor()) {
            var espera = executor.submit(() -> { clienteLogado(); return pedidos.fazerPedido(primeiro); });
            try {
                assertThat(primeiraNoAsaas.await(20, java.util.concurrent.TimeUnit.SECONDS)).isTrue();

                pedidos.fazerPedido(segundo);

                assertThat(espera.isDone()).isFalse();
                assertThat(estoque()).isEqualTo(91);
            } finally {
                liberarPrimeira.countDown();
            }
            assertThat(espera.get(20, java.util.concurrent.TimeUnit.SECONDS).getPagamento().getIdCobranca()).isEqualTo("pay_fila_1");
        }
    }

    // ---- Várias threads de verdade ----

    /** Roda as ações juntas, cada uma com o cliente logado na própria thread. Devolve quantas terminaram sem erro. */
    int aoMesmoTempo(List<Runnable> acoes) throws Exception {
        var largada = new java.util.concurrent.CountDownLatch(1);
        try (var executor = java.util.concurrent.Executors.newFixedThreadPool(acoes.size())) {
            var resultados = acoes.stream().map(acao -> executor.submit(() -> {
                clienteLogado();
                largada.await();
                acao.run();
                return null;
            })).toList();
            largada.countDown();
            int certos = 0;
            for (var resultado : resultados) {
                try {
                    resultado.get(30, java.util.concurrent.TimeUnit.SECONDS);
                    certos++;
                } catch (java.util.concurrent.ExecutionException e) {
                    // recusado: quem chama confere quantos passaram e o estado do banco
                }
            }
            return certos;
        }
    }

    @Test
    void comprasSimultaneasNaoVendemAlemDoEstoque() throws Exception {
        criar(); // o cadastro do cliente no Asaas não faz parte da disputa
        estoqueInicial(6);
        List<Runnable> compras = java.util.stream.IntStream.range(0, 4).mapToObj(i -> novoPedido())
                .<Runnable>map(pedido -> () -> pedidos.fazerPedido(pedido)).toList();

        int vendidos = aoMesmoTempo(compras);

        assertThat(vendidos).isEqualTo(2);
        assertThat(estoque()).isZero();
    }

    @Test
    void cancelamentosSimultaneosDoMesmoPedidoDevolvemOEstoqueUmaVez() throws Exception {
        Pedido pedido = criar();
        Runnable cancelar = () -> pedidos.cancelarPedido(pedido.getId());

        aoMesmoTempo(List.of(cancelar, cancelar, cancelar));

        assertThat(pedidos.findById(pedido.getId()).getStatus()).isEqualTo(StatusEnum.CANCELADO);
        assertThat(estoque()).isEqualTo(100);
        assertThat(historico()).containsExactly("VENDA -3=97", "CANCELAMENTO 3=100");
    }

    @Test
    void pedidosComOsMesmosProdutosEmOrdemTrocadaNaoTravamUmAoOutro() throws Exception {
        criar();
        banco(() -> {
            sql("INSERT INTO PRODUTOS (id,nome,descricao,autor,categoria,endereco_imagem,preco,preco_original,estoque,altura,"
                    + "largura,profundidade,peso,condicao,funcionario_id,informacao_fiscal_id,texto_busca,autor_busca) "
                    + "SELECT 9602,'Outro Produto Fluxo',descricao,autor,categoria,endereco_imagem,preco,preco_original,100,altura,"
                    + "largura,profundidade,peso,condicao,funcionario_id,informacao_fiscal_id,texto_busca,autor_busca FROM PRODUTOS WHERE id=9601");
            return null;
        });
        List<Runnable> compras = java.util.stream.IntStream.range(0, 6).mapToObj(i -> banco(() -> {
            var itens = new java.util.ArrayList<>(List.of(new ItemProdutoPedido(produtos.findById(9601L), 1),
                    new ItemProdutoPedido(produtos.findById(9602L), 1)));
            if (i % 2 == 0) java.util.Collections.reverse(itens);
            return new Pedido(clientes.findById(9601L), enderecos.findById(9601L), itens, 1L, TipoPagamentoEnum.PIX);
        })).<Runnable>map(pedido -> () -> pedidos.fazerPedido(pedido)).toList();

        assertThat(aoMesmoTempo(compras)).isEqualTo(6);
        assertThat(estoque()).isEqualTo(91);
    }
}
