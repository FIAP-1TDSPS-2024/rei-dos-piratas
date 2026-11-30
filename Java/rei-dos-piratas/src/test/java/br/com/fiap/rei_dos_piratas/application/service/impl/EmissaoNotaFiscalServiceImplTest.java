package br.com.fiap.rei_dos_piratas.application.service.impl;

import br.com.fiap.rei_dos_piratas.domain.Enum.StatusNotaFiscalEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.TipoPagamentoEnum;
import br.com.fiap.rei_dos_piratas.domain.entity.*;
import br.com.fiap.rei_dos_piratas.domain.entity.fiscal.*;
import br.com.fiap.rei_dos_piratas.domain.exceptions.NotaFiscalSemRespostaException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.ResourceNotFoundException;
import br.com.fiap.rei_dos_piratas.domain.gateway.ExecutorTransacional;
import br.com.fiap.rei_dos_piratas.domain.gateway.GatewayNfe;
import br.com.fiap.rei_dos_piratas.domain.gateway.NotaFiscalAceita;
import br.com.fiap.rei_dos_piratas.domain.gateway.SolicitacaoNotaFiscal;
import br.com.fiap.rei_dos_piratas.domain.repository.DadosEmpresaRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.PedidoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class EmissaoNotaFiscalServiceImplTest {

    private static final RegraNotaFiscal REGRA = new RegraNotaFiscal(0, 2);

    /** Executa na hora e registra se o trecho está dentro de uma transação. */
    static class ExecutorTransacionalFalso implements ExecutorTransacional {
        boolean dentroDeTransacao;

        @Override
        public <T> T emTransacao(Supplier<T> operacao) {
            dentroDeTransacao = true;
            try {
                return operacao.get();
            } finally {
                dentroDeTransacao = false;
            }
        }
    }

    private PedidoRepository pedidoRepository;
    private DadosEmpresaRepository dadosEmpresaRepository;
    private GatewayNfe gatewayNfe;
    private ExecutorTransacionalFalso executor;
    private EmissaoNotaFiscalServiceImpl service;

    @BeforeEach
    void setUp() {
        pedidoRepository = mock(PedidoRepository.class);
        when(pedidoRepository.update(any(Pedido.class))).thenAnswer(inv -> inv.getArgument(0));
        dadosEmpresaRepository = mock(DadosEmpresaRepository.class);
        DadosEmpresa loja = mock(DadosEmpresa.class);
        when(loja.getStateAbbr()).thenReturn("SP");
        when(dadosEmpresaRepository.get()).thenReturn(loja);
        gatewayNfe = mock(GatewayNfe.class);
        executor = new ExecutorTransacionalFalso();
        service = new EmissaoNotaFiscalServiceImpl(pedidoRepository, dadosEmpresaRepository, gatewayNfe, executor, REGRA);
    }

    private Pedido pedidoPago(Long id) {
        Cliente cliente = new Cliente();
        cliente.setNomeCompleto("João Silva");
        cliente.setCpf("52998224725");
        Endereco endereco = new Endereco();
        endereco.setLogradouro("Avenida Paulista");
        endereco.setNumero(123);
        endereco.setBairro("Bela Vista");
        endereco.setCep("01310100");
        endereco.setCidade(new Cidade(1L, "Rio de Janeiro", new Estado(1L, "Rio de Janeiro", "RJ"), "3304557"));

        InformacaoFiscal perfil = new InformacaoFiscal(1L, "Mangá", null,
                new Ncm(49019900L, "Outros livros", null), new OrigemMercadoria(0L, "Nacional", null),
                new Cfop(5102L, "Venda no estado", null), new Cfop(6108L, "Venda para outro estado", null),
                new Csosn(300L, "Imune", null), new UnidadeComercial(1L, "UN", "Unidade", null),
                new CstPisCofins(7L, "Isenta", null), new CstPisCofins(7L, "Isenta", null), null);
        Produto produto = new Produto(7L);
        produto.setNome("One Piece vol. 1");
        produto.setPreco(new BigDecimal("39.90"));
        produto.setInformacaoFiscal(perfil);

        Pedido pedido = new Pedido(cliente, endereco, List.of(new ItemProdutoPedido(produto, 1)), 1L, TipoPagamentoEnum.PIX);
        pedido.setId(id);
        pedido.setValorFrete(new BigDecimal("15.50"));
        pedido.setNotaFiscal(NotaFiscal.venda(id));
        return pedido;
    }

    @Test
    void emiteANotaPendenteERegistraOAceite() {
        Pedido pedido = pedidoPago(10L);
        when(pedidoRepository.findById(10L)).thenReturn(pedido);
        when(gatewayNfe.emitir(any())).thenReturn(new NotaFiscalAceita("nf_123", StatusNotaFiscalEnum.PROCESSANDO));

        service.emitirNotaDeVenda(10L);

        assertThat(pedido.getNotaFiscal().getIdDocumento()).isEqualTo("nf_123");
        assertThat(pedido.getNotaFiscal().getStatus()).isEqualTo(StatusNotaFiscalEnum.PROCESSANDO);
        verify(pedidoRepository).update(pedido);
    }

    @Test
    void chamaOEmissorForaDaTransacao() {
        Pedido pedido = pedidoPago(10L);
        when(pedidoRepository.findById(10L)).thenReturn(pedido);
        boolean[] dentroDaTransacao = {true};
        when(gatewayNfe.emitir(any())).thenAnswer(inv -> {
            dentroDaTransacao[0] = executor.dentroDeTransacao;
            return new NotaFiscalAceita("nf_123", StatusNotaFiscalEnum.PROCESSANDO);
        });

        service.emitirNotaDeVenda(10L);

        assertThat(dentroDaTransacao[0]).isFalse();
    }

    @Test
    void solicitacaoUsaAChaveDaNotaOsIndicadoresDaRegraEAUfDaLoja() {
        Pedido pedido = pedidoPago(10L);
        when(pedidoRepository.findById(10L)).thenReturn(pedido);
        when(gatewayNfe.emitir(any())).thenReturn(new NotaFiscalAceita("nf_123", StatusNotaFiscalEnum.PROCESSANDO));

        service.emitirNotaDeVenda(10L);

        ArgumentCaptor<SolicitacaoNotaFiscal> captor = ArgumentCaptor.forClass(SolicitacaoNotaFiscal.class);
        verify(gatewayNfe).emitir(captor.capture());
        SolicitacaoNotaFiscal solicitacao = captor.getValue();
        assertThat(solicitacao.chaveIdempotencia()).isEqualTo("nfe-pedido-10");
        assertThat(solicitacao.modalidadeFrete()).isZero();
        assertThat(solicitacao.indicadorPresenca()).isEqualTo(2);
        // loja em SP, entrega no RJ
        assertThat(solicitacao.itens().get(0).cfop()).isEqualTo("6108");
    }

    @Test
    void pedidoSemNotaNaoChamaOEmissor() {
        Pedido pedido = pedidoPago(10L);
        pedido.setNotaFiscal(null);
        when(pedidoRepository.findById(10L)).thenReturn(pedido);

        service.emitirNotaDeVenda(10L);

        verify(gatewayNfe, never()).emitir(any());
    }

    @Test
    void notaJaEnviadaAoEmissorNaoEEmitidaDeNovo() {
        Pedido pedido = pedidoPago(10L);
        pedido.getNotaFiscal().setIdDocumento("nf_123");
        pedido.getNotaFiscal().setStatus(StatusNotaFiscalEnum.PROCESSANDO);
        when(pedidoRepository.findById(10L)).thenReturn(pedido);

        service.emitirNotaDeVenda(10L);

        verify(gatewayNfe, never()).emitir(any());
    }

    @Test
    void emissorSemRespostaMantemANotaAguardandoEmissao() {
        Pedido pedido = pedidoPago(10L);
        when(pedidoRepository.findById(10L)).thenReturn(pedido);
        when(gatewayNfe.emitir(any())).thenThrow(new NotaFiscalSemRespostaException("sem resposta"));

        assertThatThrownBy(() -> service.emitirNotaDeVenda(10L)).isInstanceOf(NotaFiscalSemRespostaException.class);

        assertThat(pedido.getNotaFiscal().aguardaEmissao()).isTrue();
        verify(pedidoRepository, never()).update(any());
    }

    @Test
    void aceiteReleONotaENaoRebaixaOResultadoQueJaChegou() {
        Pedido antes = pedidoPago(10L);
        Pedido depois = pedidoPago(10L);
        depois.getNotaFiscal().setStatus(StatusNotaFiscalEnum.AUTORIZADA);
        when(pedidoRepository.findById(10L)).thenReturn(antes, depois);
        when(gatewayNfe.emitir(any())).thenReturn(new NotaFiscalAceita("nf_123", StatusNotaFiscalEnum.PROCESSANDO));

        service.emitirNotaDeVenda(10L);

        assertThat(depois.getNotaFiscal().getStatus()).isEqualTo(StatusNotaFiscalEnum.AUTORIZADA);
        assertThat(depois.getNotaFiscal().getIdDocumento()).isEqualTo("nf_123");
        verify(pedidoRepository).update(depois);
    }

    @Test
    void pedidoInexistenteViraRecursoNaoEncontrado() {
        when(pedidoRepository.findById(99L)).thenThrow(new NoSuchElementException());

        assertThatThrownBy(() -> service.emitirNotaDeVenda(99L)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void notaDePedidoCanceladoNaoEEmitida() {
        Pedido pedido = pedidoPago(10L);
        pedido.setStatus(br.com.fiap.rei_dos_piratas.domain.Enum.StatusEnum.CANCELADO);
        when(pedidoRepository.findById(10L)).thenReturn(pedido);

        service.emitirNotaDeVenda(10L);

        verify(gatewayNfe, never()).emitir(any());
    }
}
