package br.com.fiap.rei_dos_piratas.application.service.impl;

import br.com.fiap.rei_dos_piratas.application.service.EmailService;
import br.com.fiap.rei_dos_piratas.application.service.NotaFiscalService;
import br.com.fiap.rei_dos_piratas.domain.Enum.StatusEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.TipoEmailEnum;
import br.com.fiap.rei_dos_piratas.domain.entity.SolicitacaoEmail;
import br.com.fiap.rei_dos_piratas.domain.entity.Devolucao;
import br.com.fiap.rei_dos_piratas.domain.entity.Pedido;
import br.com.fiap.rei_dos_piratas.domain.entity.fiscal.EventoNfe;
import br.com.fiap.rei_dos_piratas.domain.entity.fiscal.NotaFiscal;
import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.ResourceNotFoundException;
import br.com.fiap.rei_dos_piratas.domain.gateway.*;
import br.com.fiap.rei_dos_piratas.domain.repository.DevolucaoRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.PedidoRepository;
import lombok.extern.slf4j.Slf4j;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

/**
 * Chamadas ao emissor e ao armazenamento ficam fora de transação; cada resultado é gravado numa transação
 * própria que relê a nota (um webhook pode ter mudado a nota no meio) e não rebaixa o status.
 */
@Slf4j
public class NotaFiscalServiceImpl implements NotaFiscalService {

    private static final String TIPO_XML = "application/xml";
    private static final String TIPO_PDF = "application/pdf";

    private final PedidoRepository pedidoRepository;
    private final DevolucaoRepository devolucaoRepository;
    private final GatewayNfe gatewayNfe;
    private final GatewayArquivo arquivos;
    private final ExecutorTransacional executorTransacional;
    private final EmailService emailService;

    public NotaFiscalServiceImpl(PedidoRepository pedidoRepository,
                                 DevolucaoRepository devolucaoRepository,
                                 GatewayNfe gatewayNfe, GatewayArquivo arquivos, ExecutorTransacional executorTransacional,
                                 EmailService emailService) {
        this.pedidoRepository = pedidoRepository;
        this.devolucaoRepository = devolucaoRepository;
        this.gatewayNfe = gatewayNfe;
        this.arquivos = arquivos;
        this.executorTransacional = executorTransacional;
        this.emailService = emailService;
    }

    @Override
    public void atualizarSituacao(Long pedidoId) {
        String idDocumento = this.executorTransacional.emTransacao(() -> this.documentoNoEmissor(pedidoId));
        if (idDocumento == null) {
            log.info("[NFE] Nota do pedido ID={} ainda não chegou ao emissor: nada a consultar", pedidoId);
            return;
        }

        SituacaoNotaFiscal situacao = this.gatewayNfe.consultar(idDocumento);

        ProximosPassos passos = this.executorTransacional.emTransacao(
                () -> this.aplicarSituacaoNoPedido(this.buscarPedido(pedidoId), situacao));
        this.concluir(idDocumento, passos);
    }

    @Override
    public boolean processarEvento(EventoNfe evento) {
        String idDocumento = evento.idDocumento();
        ProximosPassos passos = this.executorTransacional.emTransacao(() -> this.aplicarEvento(evento));
        if (passos == null) {
            log.warn("[NFE] Evento {} do documento {} não é de nenhuma nota nossa: descartado",
                    evento.tipoOriginal(), idDocumento);
            return false;
        }
        this.concluir(idDocumento, passos);
        return true;
    }

    /** Nota do pedido ou, se não houver, da devolução com o mesmo id de documento; nulo se não é nossa. */
    private ProximosPassos aplicarEvento(EventoNfe evento) {
        var pedido = this.pedidoRepository.findByIdDocumentoNotaFiscal(evento.idDocumento());
        if (pedido.isPresent()) {
            return this.aplicarSituacaoNoPedido(pedido.get(), evento.situacao());
        }
        return this.devolucaoRepository.findByIdDocumentoNotaFiscal(evento.idDocumento())
                .map(devolucao -> this.aplicarSituacaoNaDevolucao(devolucao, evento.situacao()))
                .orElse(null);
    }

    /** Depois de gravar a situação, fora de transação: envia a nota ao cliente, guarda o XML e cancela a nota de pedido cancelado. */
    private void concluir(String idDocumento, ProximosPassos passos) {
        // Primeiro o e-mail: ele não lança exceção, e a falha do XML (que sobe para nova tentativa) não pode
        // impedi-lo, porque na próxima tentativa a nota já está autorizada e o e-mail não é gerado de novo
        if (passos.emailNotaFiscal() != null) {
            this.enviarNotaAoCliente(idDocumento, passos.pedidoId(), passos.emailNotaFiscal());
        }

        if (passos.chaveXml() != null) {
            // Falha aqui deixa a nota autorizada sem XML: a próxima consulta ou evento tenta guardar de novo
            byte[] xml = this.gatewayNfe.baixarXml(idDocumento);
            this.arquivos.salvar(passos.chaveXml(), xml, TIPO_XML);
            this.executorTransacional.emTransacaoSemRetorno(() -> this.registrarXml(passos, passos.chaveXml()));
        }

        if (passos.cancelarNotaDoPedido()) {
            // Autorização chegou depois do cancelamento do pedido: a mercadoria não circulou
            log.info("[NFE] Nota do pedido cancelado ID={} autorizada: cancelando no emissor", passos.pedidoId());
            this.cancelarNotaDeVenda(passos.pedidoId(), NotaFiscal.JUSTIFICATIVA_PEDIDO_CANCELADO);
        }
    }

    /**
     * Fora de transação. DANFE indisponível não impede o e-mail (vai sem anexo; o cliente baixa na área da conta).
     * Falha no envio não desfaz a nota nem faz o evento ser reprocessado: o e-mail fica gravado sem data de envio.
     */
    private void enviarNotaAoCliente(String idDocumento, Long pedidoId, SolicitacaoEmail semAnexo) {
        SolicitacaoEmail solicitacao;
        try {
            byte[] danfe = this.gatewayNfe.baixarDanfe(idDocumento);
            AnexoEmail anexo = new AnexoEmail("nota-fiscal-pedido-" + pedidoId + ".pdf", TIPO_PDF, danfe);
            solicitacao = comDanfe(semAnexo, true, List.of(anexo));
        } catch (RuntimeException e) {
            log.warn("[EMAIL-NFE] DANFE indisponível, enviando sem anexo - pedido ID={}, erro={}",
                    pedidoId, e.getClass().getSimpleName());
            solicitacao = comDanfe(semAnexo, false, List.of());
        }

        try {
            this.emailService.enviar(solicitacao);
            log.info("[EMAIL-NFE] Nota fiscal enviada - pedido ID={}", pedidoId);
        } catch (RuntimeException e) {
            log.error("[EMAIL-NFE] Falha ao enviar nota fiscal - pedido ID={}, erro={}",
                    pedidoId, e.getClass().getSimpleName());
        }
    }

    private static SolicitacaoEmail comDanfe(SolicitacaoEmail base, boolean danfeAnexo, List<AnexoEmail> anexos) {
        Map<String, Object> variaveis = new HashMap<>(base.variaveis());
        variaveis.put("danfeAnexo", danfeAnexo);
        return new SolicitacaoEmail(base.destinatario(), base.tipo(), base.assunto(), variaveis, base.pedidoId(), anexos);
    }

    /** Montado na transação que autorizou a nota; o DANFE é anexado depois do commit. */
    private static SolicitacaoEmail emailDaNota(Pedido pedido, NotaFiscal nota) {
        Map<String, Object> variaveis = new HashMap<>();
        variaveis.put("numeroPedido", pedido.getId());
        variaveis.put("numeroNota", nota.getNumero());
        variaveis.put("serie", nota.getSerie());
        variaveis.put("chaveAcesso", nota.getChaveAcesso());
        return new SolicitacaoEmail(pedido.getCliente(), TipoEmailEnum.NOTA_FISCAL,
                "Nota fiscal do pedido nº " + pedido.getId(), variaveis, pedido.getId(), List.of());
    }

    /**
     * O que fazer depois de aplicar a situação: guardar o XML (chave), cancelar a nota e/ou enviar a nota ao cliente
     * (só quando a nota de venda foi autorizada agora). A nota é do pedido ({@code pedidoId}) ou da devolução
     * ({@code devolucaoId}).
     */
    private record ProximosPassos(Long pedidoId, Long devolucaoId, String chaveXml, boolean cancelarNotaDoPedido,
                                  SolicitacaoEmail emailNotaFiscal) {}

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

    private ProximosPassos aplicarSituacaoNoPedido(Pedido pedido, SituacaoNotaFiscal situacao) {
        NotaFiscal nota = pedido.getNotaFiscal();
        boolean jaAutorizada = nota.autorizada();
        nota.aplicarSituacao(situacao);
        this.pedidoRepository.update(pedido);
        log.info("[NFE] Situação da nota do pedido ID={} atualizada: status={}", pedido.getId(), nota.getStatus());
        boolean pedidoCancelado = pedido.getStatus() == StatusEnum.CANCELADO;
        boolean autorizadaAgora = !jaAutorizada && nota.autorizada();
        return new ProximosPassos(pedido.getId(), null,
                nota.precisaGuardarXml() ? nota.chaveArquivoXml() : null,
                pedidoCancelado && nota.autorizada(),
                autorizadaAgora && !pedidoCancelado ? emailDaNota(pedido, nota) : null);
    }

    private ProximosPassos aplicarSituacaoNaDevolucao(Devolucao devolucao, SituacaoNotaFiscal situacao) {
        NotaFiscal nota = devolucao.getNotaFiscal();
        nota.aplicarSituacao(situacao);
        this.devolucaoRepository.update(devolucao);
        log.info("[NFE] Situação da nota da devolução ID={} atualizada: status={}", devolucao.getId(), nota.getStatus());
        return new ProximosPassos(null, devolucao.getId(),
                nota.precisaGuardarXml() ? nota.chaveArquivoXml() : null, false, null);
    }

    /** Relê o dono da nota (pedido ou devolução) e grava a chave do XML, se ainda não tiver. */
    private void registrarXml(ProximosPassos dono, String chaveXml) {
        if (dono.pedidoId() != null) {
            Pedido pedido = this.buscarPedido(dono.pedidoId());
            if (pedido.getNotaFiscal().getChaveXml() == null) {
                pedido.getNotaFiscal().registrarXml(chaveXml);
                this.pedidoRepository.update(pedido);
            }
            log.info("[NFE] XML da nota do pedido ID={} guardado no armazenamento", dono.pedidoId());
            return;
        }
        Devolucao devolucao = this.devolucaoRepository.findById(dono.devolucaoId());
        if (devolucao.getNotaFiscal().getChaveXml() == null) {
            devolucao.getNotaFiscal().registrarXml(chaveXml);
            this.devolucaoRepository.update(devolucao);
        }
        log.info("[NFE] XML da nota da devolução ID={} guardado no armazenamento", dono.devolucaoId());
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
