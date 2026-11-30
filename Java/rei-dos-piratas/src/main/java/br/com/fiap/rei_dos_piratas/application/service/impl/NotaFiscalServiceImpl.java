package br.com.fiap.rei_dos_piratas.application.service.impl;

import br.com.fiap.rei_dos_piratas.application.service.NotaFiscalService;
import br.com.fiap.rei_dos_piratas.domain.Enum.StatusEnum;
import br.com.fiap.rei_dos_piratas.domain.entity.Pedido;
import br.com.fiap.rei_dos_piratas.domain.entity.fiscal.NotaFiscal;
import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.ResourceNotFoundException;
import br.com.fiap.rei_dos_piratas.domain.gateway.*;
import br.com.fiap.rei_dos_piratas.domain.repository.PedidoRepository;
import lombok.extern.slf4j.Slf4j;

import java.util.NoSuchElementException;

/**
 * Chamadas ao emissor e ao armazenamento ficam fora de transação; cada resultado é gravado numa transação
 * própria que relê a nota (um webhook pode ter mudado a nota no meio) e não rebaixa o status.
 */
@Slf4j
public class NotaFiscalServiceImpl implements NotaFiscalService {

    private static final String TIPO_XML = "application/xml";

    private final PedidoRepository pedidoRepository;
    private final GatewayNfe gatewayNfe;
    private final GatewayArquivo arquivos;
    private final ExecutorTransacional executorTransacional;

    public NotaFiscalServiceImpl(PedidoRepository pedidoRepository, GatewayNfe gatewayNfe, GatewayArquivo arquivos,
                                 ExecutorTransacional executorTransacional) {
        this.pedidoRepository = pedidoRepository;
        this.gatewayNfe = gatewayNfe;
        this.arquivos = arquivos;
        this.executorTransacional = executorTransacional;
    }

    @Override
    public void atualizarSituacao(Long pedidoId) {
        String idDocumento = this.executorTransacional.emTransacao(() -> this.documentoNoEmissor(pedidoId));
        if (idDocumento == null) {
            log.info("[NFE] Nota do pedido ID={} ainda não chegou ao emissor: nada a consultar", pedidoId);
            return;
        }

        SituacaoNotaFiscal situacao = this.gatewayNfe.consultar(idDocumento);

        ProximosPassos passos = this.executorTransacional.emTransacao(() -> this.aplicarSituacao(pedidoId, situacao));

        if (passos.chaveXml() != null) {
            // Falha aqui deixa a nota autorizada sem XML: a próxima consulta tenta guardar de novo
            byte[] xml = this.gatewayNfe.baixarXml(idDocumento);
            this.arquivos.salvar(passos.chaveXml(), xml, TIPO_XML);
            this.executorTransacional.emTransacaoSemRetorno(() -> this.registrarXml(pedidoId, passos.chaveXml()));
        }

        if (passos.cancelar()) {
            // Autorização chegou depois do cancelamento do pedido: a mercadoria não circulou
            log.info("[NFE] Nota do pedido cancelado ID={} autorizada: cancelando no emissor", pedidoId);
            this.cancelarNotaDeVenda(pedidoId, NotaFiscal.JUSTIFICATIVA_PEDIDO_CANCELADO);
        }
    }

    /** O que fazer depois de aplicar a situação: guardar o XML (chave) e/ou cancelar a nota. */
    private record ProximosPassos(String chaveXml, boolean cancelar) {}

    @Override
    public void cancelarNotaDeVenda(Long pedidoId, String justificativa) {
        String idDocumento = this.executorTransacional.emTransacao(() -> {
            NotaFiscal nota = this.notaDoPedido(pedidoId);
            if (nota == null) {
                throw new RegraDeNegocioException("O pedido " + pedidoId + " não tem nota fiscal para cancelar.");
            }
            nota.exigirCancelavel();
            return nota.getIdDocumento();
        });

        NotaFiscalCancelada cancelamento = this.gatewayNfe.cancelar(idDocumento, justificativa);

        this.executorTransacional.emTransacaoSemRetorno(() -> {
            Pedido pedido = this.buscarPedido(pedidoId);
            pedido.getNotaFiscal().registrarCancelamento(cancelamento);
            this.pedidoRepository.update(pedido);
            log.info("[NFE] Nota de venda do pedido ID={} cancelada no emissor: status={}",
                    pedidoId, pedido.getNotaFiscal().getStatus());
        });
    }

    @Override
    public byte[] baixarDanfe(Long pedidoId) {
        NotaFiscal nota = this.notaDoPedido(pedidoId);
        if (nota == null) {
            throw new ResourceNotFoundException("O pedido " + pedidoId + " não tem nota fiscal.");
        }
        nota.exigirDanfeDisponivel();
        return this.gatewayNfe.baixarDanfe(nota.getIdDocumento());
    }

    @Override
    public java.util.List<Pedido> listarPedidosComNotaACancelar() {
        return this.pedidoRepository.findCanceladosComNotaAutorizada();
    }

    @Override
    public void cancelarNotaDePedidoCancelado(Long pedidoId) {
        if (this.buscarPedido(pedidoId).getStatus() != StatusEnum.CANCELADO) {
            throw new RegraDeNegocioException("Só a nota de um pedido cancelado pode ser cancelada por aqui.");
        }
        this.cancelarNotaDeVenda(pedidoId, NotaFiscal.JUSTIFICATIVA_PEDIDO_CANCELADO);
    }

    /** Id da nota no emissor; nulo se ainda não foi aceita por ele. */
    private String documentoNoEmissor(Long pedidoId) {
        NotaFiscal nota = this.notaDoPedido(pedidoId);
        return nota == null ? null : nota.getIdDocumento();
    }

    private ProximosPassos aplicarSituacao(Long pedidoId, SituacaoNotaFiscal situacao) {
        Pedido pedido = this.buscarPedido(pedidoId);
        NotaFiscal nota = pedido.getNotaFiscal();
        nota.aplicarSituacao(situacao);
        this.pedidoRepository.update(pedido);
        log.info("[NFE] Situação da nota do pedido ID={} atualizada: status={}", pedidoId, nota.getStatus());
        return new ProximosPassos(
                nota.precisaGuardarXml() ? nota.chaveArquivoXml() : null,
                pedido.getStatus() == StatusEnum.CANCELADO && nota.autorizada());
    }

    private void registrarXml(Long pedidoId, String chaveXml) {
        Pedido pedido = this.buscarPedido(pedidoId);
        if (pedido.getNotaFiscal().getChaveXml() == null) {
            pedido.getNotaFiscal().registrarXml(chaveXml);
            this.pedidoRepository.update(pedido);
        }
        log.info("[NFE] XML da nota do pedido ID={} guardado no armazenamento", pedidoId);
    }

    private NotaFiscal notaDoPedido(Long pedidoId) {
        return this.buscarPedido(pedidoId).getNotaFiscal();
    }

    private Pedido buscarPedido(Long pedidoId) {
        try {
            return this.pedidoRepository.findById(pedidoId);
        } catch (NoSuchElementException e) {
            throw new ResourceNotFoundException("Não foi possível encontrar um pedido com o id " + pedidoId);
        }
    }
}
