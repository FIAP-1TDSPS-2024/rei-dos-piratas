package br.com.fiap.rei_dos_piratas.application.service.impl;

import br.com.fiap.rei_dos_piratas.domain.Enum.StatusNotaFiscalEnum;
import br.com.fiap.rei_dos_piratas.domain.entity.Pedido;
import br.com.fiap.rei_dos_piratas.domain.entity.fiscal.NotaFiscal;
import br.com.fiap.rei_dos_piratas.domain.exceptions.ArmazenamentoArquivoException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.NotaFiscalSemRespostaException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.ResourceNotFoundException;
import br.com.fiap.rei_dos_piratas.domain.gateway.*;
import br.com.fiap.rei_dos_piratas.domain.repository.PedidoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.NoSuchElementException;
import java.util.function.Supplier;

import static br.com.fiap.rei_dos_piratas.domain.Enum.StatusNotaFiscalEnum.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class NotaFiscalServiceImplTest {

    private static final String CHAVE = "35261145920661000173550010000001231000001234";
    private static final byte[] XML = "<nfeProc/>".getBytes();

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
    private br.com.fiap.rei_dos_piratas.domain.repository.DevolucaoRepository devolucaoRepository;
    private GatewayNfe gatewayNfe;
    private GatewayArquivo arquivos;
    private ExecutorTransacionalFalso executor;
    private NotaFiscalServiceImpl service;
    private Pedido pedido;

    @BeforeEach
    void setUp() {
        pedidoRepository = mock(PedidoRepository.class);
        when(pedidoRepository.update(any(Pedido.class))).thenAnswer(inv -> inv.getArgument(0));
        gatewayNfe = mock(GatewayNfe.class);
        arquivos = mock(GatewayArquivo.class);
        executor = new ExecutorTransacionalFalso();
        devolucaoRepository = mock(br.com.fiap.rei_dos_piratas.domain.repository.DevolucaoRepository.class);
        when(devolucaoRepository.update(any())).thenAnswer(inv -> inv.getArgument(0));
        when(pedidoRepository.findByIdDocumentoNotaFiscal(any())).thenReturn(java.util.Optional.empty());
        when(devolucaoRepository.findByIdDocumentoNotaFiscal(any())).thenReturn(java.util.Optional.empty());
        service = new NotaFiscalServiceImpl(pedidoRepository, devolucaoRepository, gatewayNfe, arquivos, executor);

        pedido = new Pedido();
        pedido.setId(10L);
        NotaFiscal nota = NotaFiscal.venda(10L);
        nota.setDataSolicitacao(LocalDateTime.of(2026, 11, 30, 10, 0));
        nota.setIdDocumento("nf_123");
        nota.setStatus(PROCESSANDO);
        pedido.setNotaFiscal(nota);
        when(pedidoRepository.findById(10L)).thenReturn(pedido);
    }

    private SituacaoNotaFiscal autorizada() {
        return new SituacaoNotaFiscal("nf_123", AUTORIZADA, 123, 1, CHAVE, "135260000000001", null, null);
    }

    private void notaAutorizada() {
        pedido.getNotaFiscal().aplicarSituacao(autorizada());
    }

    // ---- consulta ----

    @Test
    void consultaAplicaASituacaoDoEmissorNaNota() {
        when(gatewayNfe.consultar("nf_123")).thenReturn(new SituacaoNotaFiscal("nf_123", REJEITADA, null, null, null, null, "778", "NCM inexistente"));

        service.atualizarSituacao(10L);

        assertThat(pedido.getNotaFiscal().getStatus()).isEqualTo(REJEITADA);
        assertThat(pedido.getNotaFiscal().getMotivoRejeicao()).isEqualTo("NCM inexistente");
        verify(pedidoRepository).update(pedido);
    }

    @Test
    void notaAutorizadaTemOXmlGuardadoNoArmazenamento() {
        when(gatewayNfe.consultar("nf_123")).thenReturn(autorizada());
        when(gatewayNfe.baixarXml("nf_123")).thenReturn(XML);

        service.atualizarSituacao(10L);

        String chaveXml = "notas-fiscais/2026/" + CHAVE + ".xml";
        verify(arquivos).salvar(chaveXml, XML, "application/xml");
        assertThat(pedido.getNotaFiscal().getChaveXml()).isEqualTo(chaveXml);
    }

    @Test
    void chamadasAoEmissorEAoArmazenamentoFicamForaDaTransacao() {
        boolean[] dentro = {false};
        when(gatewayNfe.consultar("nf_123")).thenAnswer(inv -> {
            dentro[0] |= executor.dentroDeTransacao;
            return autorizada();
        });
        when(gatewayNfe.baixarXml("nf_123")).thenAnswer(inv -> {
            dentro[0] |= executor.dentroDeTransacao;
            return XML;
        });
        doAnswer(inv -> {
            dentro[0] |= executor.dentroDeTransacao;
            return null;
        }).when(arquivos).salvar(anyString(), any(), anyString());

        service.atualizarSituacao(10L);

        assertThat(dentro[0]).isFalse();
    }

    @Test
    void notaComXmlJaGuardadoNaoBaixaDeNovo() {
        notaAutorizada();
        pedido.getNotaFiscal().registrarXml("notas-fiscais/2026/" + CHAVE + ".xml");
        when(gatewayNfe.consultar("nf_123")).thenReturn(autorizada());

        service.atualizarSituacao(10L);

        verify(gatewayNfe, never()).baixarXml(any());
        verify(arquivos, never()).salvar(any(), any(), any());
    }

    @Test
    void notaAindaEmProcessamentoNaoBaixaXml() {
        when(gatewayNfe.consultar("nf_123")).thenReturn(new SituacaoNotaFiscal("nf_123", PROCESSANDO, null, null, null, null, null, null));

        service.atualizarSituacao(10L);

        verify(gatewayNfe, never()).baixarXml(any());
    }

    @Test
    void notaQueAindaNaoChegouAoEmissorNaoEConsultada() {
        pedido.getNotaFiscal().setIdDocumento(null);
        pedido.getNotaFiscal().setStatus(SOLICITADA);

        service.atualizarSituacao(10L);

        verify(gatewayNfe, never()).consultar(any());
    }

    @Test
    void emissorSemRespostaNaoGravaNada() {
        when(gatewayNfe.consultar("nf_123")).thenThrow(new NotaFiscalSemRespostaException("sem resposta"));

        assertThatThrownBy(() -> service.atualizarSituacao(10L)).isInstanceOf(NotaFiscalSemRespostaException.class);

        assertThat(pedido.getNotaFiscal().getStatus()).isEqualTo(PROCESSANDO);
        verify(pedidoRepository, never()).update(any());
    }

    @Test
    void falhaNoArmazenamentoMantemAAutorizacaoEOXmlFicaParaAProximaConsulta() {
        when(gatewayNfe.consultar("nf_123")).thenReturn(autorizada());
        when(gatewayNfe.baixarXml("nf_123")).thenReturn(XML);
        doThrow(new ArmazenamentoArquivoException("indisponível")).when(arquivos).salvar(any(), any(), any());

        assertThatThrownBy(() -> service.atualizarSituacao(10L)).isInstanceOf(ArmazenamentoArquivoException.class);

        assertThat(pedido.getNotaFiscal().getStatus()).isEqualTo(AUTORIZADA);
        assertThat(pedido.getNotaFiscal().precisaGuardarXml()).isTrue();
    }

    @Test
    void xmlGravadoDepoisReleANota() {
        Pedido relido = new Pedido();
        relido.setId(10L);
        NotaFiscal notaRelida = NotaFiscal.venda(10L);
        notaRelida.setDataSolicitacao(LocalDateTime.of(2026, 11, 30, 10, 0));
        notaRelida.setIdDocumento("nf_123");
        notaRelida.aplicarSituacao(autorizada());
        relido.setNotaFiscal(notaRelida);
        when(pedidoRepository.findById(10L)).thenReturn(pedido, pedido, relido);
        when(gatewayNfe.consultar("nf_123")).thenReturn(autorizada());
        when(gatewayNfe.baixarXml("nf_123")).thenReturn(XML);

        service.atualizarSituacao(10L);

        assertThat(notaRelida.getChaveXml()).isEqualTo("notas-fiscais/2026/" + CHAVE + ".xml");
        verify(pedidoRepository).update(relido);
    }

    // ---- cancelamento ----

    @Test
    void cancelaANotaAutorizada() {
        notaAutorizada();
        when(gatewayNfe.cancelar("nf_123", "Pedido cancelado pelo cliente antes do envio"))
                .thenReturn(new NotaFiscalCancelada("nf_123", CANCELADA));

        service.cancelarNotaDeVenda(10L, "Pedido cancelado pelo cliente antes do envio");

        assertThat(pedido.getNotaFiscal().getStatus()).isEqualTo(CANCELADA);
        assertThat(pedido.getNotaFiscal().getDataCancelamento()).isNotNull();
        verify(pedidoRepository).update(pedido);
    }

    @Test
    void naoCancelaNotaQueNaoFoiAutorizada() {
        assertThatThrownBy(() -> service.cancelarNotaDeVenda(10L, "Pedido cancelado pelo cliente antes do envio"))
                .isInstanceOf(RegraDeNegocioException.class);

        verify(gatewayNfe, never()).cancelar(any(), any());
    }

    @Test
    void recusaDoCancelamentoNaoMudaANota() {
        notaAutorizada();
        when(gatewayNfe.cancelar(any(), any())).thenThrow(new RegraDeNegocioException("Prazo de cancelamento expirado"));

        assertThatThrownBy(() -> service.cancelarNotaDeVenda(10L, "Pedido cancelado pelo cliente antes do envio"))
                .isInstanceOf(RegraDeNegocioException.class);

        assertThat(pedido.getNotaFiscal().getStatus()).isEqualTo(AUTORIZADA);
        verify(pedidoRepository, never()).update(any());
    }

    @Test
    void pedidoSemNotaNaoTemOQueCancelar() {
        pedido.setNotaFiscal(null);

        assertThatThrownBy(() -> service.cancelarNotaDeVenda(10L, "Pedido cancelado pelo cliente antes do envio"))
                .isInstanceOf(RegraDeNegocioException.class);
    }

    // ---- DANFE ----

    @Test
    void baixaODanfeDaNotaAutorizada() {
        notaAutorizada();
        byte[] pdf = {37, 80, 68, 70};
        when(gatewayNfe.baixarDanfe("nf_123")).thenReturn(pdf);

        assertThat(service.baixarDanfe(10L)).isEqualTo(pdf);
    }

    @Test
    void danfeIndisponivelAntesDaAutorizacao() {
        assertThatThrownBy(() -> service.baixarDanfe(10L)).isInstanceOf(RegraDeNegocioException.class);

        verify(gatewayNfe, never()).baixarDanfe(any());
    }

    @Test
    void pedidoSemNotaNaoTemDanfe() {
        pedido.setNotaFiscal(null);

        assertThatThrownBy(() -> service.baixarDanfe(10L)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void pedidoInexistenteViraRecursoNaoEncontrado() {
        when(pedidoRepository.findById(99L)).thenThrow(new NoSuchElementException());

        assertThatThrownBy(() -> service.atualizarSituacao(99L)).isInstanceOf(ResourceNotFoundException.class);
    }

    // ---- autorização que chega depois do cancelamento do pedido ----

    @Test
    void notaAutorizadaDePedidoCanceladoECanceladaNoEmissor() {
        pedido.setStatus(br.com.fiap.rei_dos_piratas.domain.Enum.StatusEnum.CANCELADO);
        when(gatewayNfe.consultar("nf_123")).thenReturn(autorizada());
        when(gatewayNfe.baixarXml("nf_123")).thenReturn(XML);
        when(gatewayNfe.cancelar(eq("nf_123"), anyString())).thenReturn(new NotaFiscalCancelada("nf_123", CANCELADA));

        service.atualizarSituacao(10L);

        assertThat(pedido.getNotaFiscal().getStatus()).isEqualTo(CANCELADA);
        assertThat(pedido.getNotaFiscal().getChaveXml()).isNotNull();
    }

    @Test
    void notaAutorizadaDePedidoAtivoNaoECancelada() {
        pedido.setStatus(br.com.fiap.rei_dos_piratas.domain.Enum.StatusEnum.PREPARANDO_ENVIO);
        when(gatewayNfe.consultar("nf_123")).thenReturn(autorizada());
        when(gatewayNfe.baixarXml("nf_123")).thenReturn(XML);

        service.atualizarSituacao(10L);

        verify(gatewayNfe, never()).cancelar(any(), any());
        assertThat(pedido.getNotaFiscal().getStatus()).isEqualTo(AUTORIZADA);
    }

    // ---- nova tentativa de cancelar a nota de pedido cancelado ----

    @Test
    void novaTentativaCancelaANotaDoPedidoCancelado() {
        notaAutorizada();
        pedido.setStatus(br.com.fiap.rei_dos_piratas.domain.Enum.StatusEnum.CANCELADO);
        when(gatewayNfe.cancelar(eq("nf_123"), eq(NotaFiscal.JUSTIFICATIVA_PEDIDO_CANCELADO)))
                .thenReturn(new NotaFiscalCancelada("nf_123", CANCELADA));

        service.cancelarNotaDePedidoCancelado(10L);

        assertThat(pedido.getNotaFiscal().getStatus()).isEqualTo(CANCELADA);
    }

    @Test
    void novaTentativaRecusaPedidoQueNaoFoiCancelado() {
        notaAutorizada();
        pedido.setStatus(br.com.fiap.rei_dos_piratas.domain.Enum.StatusEnum.PREPARANDO_ENVIO);

        assertThatThrownBy(() -> service.cancelarNotaDePedidoCancelado(10L)).isInstanceOf(RegraDeNegocioException.class);

        verify(gatewayNfe, never()).cancelar(any(), any());
    }

    @Test
    void listaOsPedidosCanceladosComNotaAutorizada() {
        when(pedidoRepository.findCanceladosComNotaAutorizada()).thenReturn(java.util.List.of(pedido));

        assertThat(service.listarPedidosComNotaACancelar()).containsExactly(pedido);
    }

    // ---- eventos do emissor (webhook) ----

    private br.com.fiap.rei_dos_piratas.domain.entity.fiscal.EventoNfe eventoAutorizada(String documento) {
        return new br.com.fiap.rei_dos_piratas.domain.entity.fiscal.EventoNfe(
                br.com.fiap.rei_dos_piratas.domain.Enum.TipoEventoNfeEnum.AUTORIZADA, "nfe.authorized", documento,
                123, 1, CHAVE, "135260000000001", null, null);
    }

    @Test
    void eventoDaNotaDoPedidoAplicaASituacaoEGuardaOXml() {
        when(pedidoRepository.findByIdDocumentoNotaFiscal("nf_123")).thenReturn(java.util.Optional.of(pedido));
        when(gatewayNfe.baixarXml("nf_123")).thenReturn(XML);

        boolean aplicado = service.processarEvento(eventoAutorizada("nf_123"));

        assertThat(aplicado).isTrue();
        assertThat(pedido.getNotaFiscal().getStatus()).isEqualTo(AUTORIZADA);
        assertThat(pedido.getNotaFiscal().getChaveAcesso()).isEqualTo(CHAVE);
        assertThat(pedido.getNotaFiscal().getChaveXml()).isEqualTo("notas-fiscais/2026/" + CHAVE + ".xml");
        verify(arquivos).salvar("notas-fiscais/2026/" + CHAVE + ".xml", XML, "application/xml");
        verify(gatewayNfe, never()).consultar(any());
    }

    @Test
    void eventoBaixaEGuardaOXmlForaDaTransacao() {
        when(pedidoRepository.findByIdDocumentoNotaFiscal("nf_123")).thenReturn(java.util.Optional.of(pedido));
        boolean[] dentro = {false};
        when(gatewayNfe.baixarXml("nf_123")).thenAnswer(inv -> {
            dentro[0] |= executor.dentroDeTransacao;
            return XML;
        });
        doAnswer(inv -> {
            dentro[0] |= executor.dentroDeTransacao;
            return null;
        }).when(arquivos).salvar(anyString(), any(), anyString());

        service.processarEvento(eventoAutorizada("nf_123"));

        assertThat(dentro[0]).isFalse();
    }

    @Test
    void eventoRepetidoNaoBaixaOXmlDeNovo() {
        notaAutorizada();
        pedido.getNotaFiscal().registrarXml("notas-fiscais/2026/" + CHAVE + ".xml");
        when(pedidoRepository.findByIdDocumentoNotaFiscal("nf_123")).thenReturn(java.util.Optional.of(pedido));

        assertThat(service.processarEvento(eventoAutorizada("nf_123"))).isTrue();

        verify(gatewayNfe, never()).baixarXml(any());
    }

    @Test
    void autorizacaoQueChegaDepoisDoCancelamentoDoPedidoCancelaANota() {
        pedido.setStatus(br.com.fiap.rei_dos_piratas.domain.Enum.StatusEnum.CANCELADO);
        when(pedidoRepository.findByIdDocumentoNotaFiscal("nf_123")).thenReturn(java.util.Optional.of(pedido));
        when(gatewayNfe.baixarXml("nf_123")).thenReturn(XML);
        when(gatewayNfe.cancelar(eq("nf_123"), eq(NotaFiscal.JUSTIFICATIVA_PEDIDO_CANCELADO)))
                .thenReturn(new NotaFiscalCancelada("nf_123", CANCELADA));

        service.processarEvento(eventoAutorizada("nf_123"));

        assertThat(pedido.getNotaFiscal().getStatus()).isEqualTo(CANCELADA);
    }

    @Test
    void eventoDaNotaDeDevolucaoAtualizaADevolucao() {
        NotaFiscal venda = NotaFiscal.venda(10L);
        venda.setIdDocumento("nf_123");
        venda.aplicarSituacao(autorizada());
        NotaFiscal notaDevolucao = NotaFiscal.devolucao(venda, 5L);
        notaDevolucao.setDataSolicitacao(LocalDateTime.of(2026, 11, 30, 10, 0));
        notaDevolucao.setIdDocumento("nf_dev");
        notaDevolucao.setStatus(PROCESSANDO);
        br.com.fiap.rei_dos_piratas.domain.entity.Devolucao devolucao = new br.com.fiap.rei_dos_piratas.domain.entity.Devolucao();
        devolucao.setId(5L);
        devolucao.setNotaFiscal(notaDevolucao);
        when(devolucaoRepository.findByIdDocumentoNotaFiscal("nf_dev")).thenReturn(java.util.Optional.of(devolucao));
        when(devolucaoRepository.findById(5L)).thenReturn(devolucao);
        when(gatewayNfe.baixarXml("nf_dev")).thenReturn(XML);

        boolean aplicado = service.processarEvento(eventoAutorizada("nf_dev"));

        assertThat(aplicado).isTrue();
        assertThat(notaDevolucao.getStatus()).isEqualTo(AUTORIZADA);
        assertThat(notaDevolucao.getChaveXml()).isNotNull();
        verify(devolucaoRepository, atLeastOnce()).update(devolucao);
        verify(pedidoRepository, never()).update(any());
        verify(gatewayNfe, never()).cancelar(any(), any());
    }

    @Test
    void documentoQueNaoEDeNenhumaNotaNossaEDescartado() {
        boolean aplicado = service.processarEvento(eventoAutorizada("nf_desconhecida"));

        assertThat(aplicado).isFalse();
        verify(pedidoRepository, never()).update(any());
        verify(devolucaoRepository, never()).update(any());
        verify(gatewayNfe, never()).baixarXml(any());
    }
}
