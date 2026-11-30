package br.com.fiap.rei_dos_piratas.application.service.impl;

import br.com.fiap.rei_dos_piratas.application.service.EmissaoNotaFiscalService;
import br.com.fiap.rei_dos_piratas.domain.Enum.StatusEnum;
import br.com.fiap.rei_dos_piratas.domain.entity.Pedido;
import br.com.fiap.rei_dos_piratas.domain.entity.fiscal.NotaFiscal;
import br.com.fiap.rei_dos_piratas.domain.entity.fiscal.RegraNotaFiscal;
import br.com.fiap.rei_dos_piratas.domain.exceptions.ResourceNotFoundException;
import br.com.fiap.rei_dos_piratas.domain.gateway.ExecutorTransacional;
import br.com.fiap.rei_dos_piratas.domain.gateway.GatewayNfe;
import br.com.fiap.rei_dos_piratas.domain.gateway.NotaFiscalAceita;
import br.com.fiap.rei_dos_piratas.domain.gateway.SolicitacaoNotaFiscal;
import br.com.fiap.rei_dos_piratas.domain.repository.DadosEmpresaRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.PedidoRepository;
import lombok.extern.slf4j.Slf4j;

import java.util.NoSuchElementException;

/**
 * Emissão no padrão das chamadas externas: T1 relê o pedido e monta a solicitação, a chamada ao emissor
 * roda fora de transação e T2 relê a nota e registra o aceite sem rebaixar o que um resultado já gravou.
 */
@Slf4j
public class EmissaoNotaFiscalServiceImpl implements EmissaoNotaFiscalService {

    private final PedidoRepository pedidoRepository;
    private final DadosEmpresaRepository dadosEmpresaRepository;
    private final GatewayNfe gatewayNfe;
    private final ExecutorTransacional executorTransacional;
    private final RegraNotaFiscal regra;

    public EmissaoNotaFiscalServiceImpl(PedidoRepository pedidoRepository, DadosEmpresaRepository dadosEmpresaRepository,
                                        GatewayNfe gatewayNfe, ExecutorTransacional executorTransacional,
                                        RegraNotaFiscal regra) {
        this.pedidoRepository = pedidoRepository;
        this.dadosEmpresaRepository = dadosEmpresaRepository;
        this.gatewayNfe = gatewayNfe;
        this.executorTransacional = executorTransacional;
        this.regra = regra;
    }

    @Override
    public void emitirNotaDeVenda(Long pedidoId) {
        SolicitacaoNotaFiscal solicitacao = this.executorTransacional.emTransacao(() -> this.montarSolicitacao(pedidoId));
        if (solicitacao == null) {
            return;
        }

        NotaFiscalAceita aceite = this.gatewayNfe.emitir(solicitacao);

        this.executorTransacional.emTransacaoSemRetorno(() -> this.registrarAceite(pedidoId, aceite));
    }

    /** T1: nulo quando não há nota aguardando emissão. */
    private SolicitacaoNotaFiscal montarSolicitacao(Long pedidoId) {
        Pedido pedido = this.buscarPedido(pedidoId);
        NotaFiscal nota = pedido.getNotaFiscal();
        if (nota == null || !nota.aguardaEmissao()) {
            log.info("[NFE] Pedido ID={} sem nota de venda aguardando emissão", pedidoId);
            return null;
        }
        if (pedido.getStatus() == StatusEnum.CANCELADO) {
            // Cancelado antes de a nota chegar ao emissor: não há venda a documentar
            log.info("[NFE] Pedido ID={} cancelado: nota de venda não será emitida", pedidoId);
            return null;
        }
        String ufLoja = this.dadosEmpresaRepository.get().getStateAbbr();
        return SolicitacaoNotaFiscal.venda(pedido, nota, ufLoja, this.regra);
    }

    /** T2: relê a nota (o resultado pode ter chegado antes) e registra o aceite. */
    private void registrarAceite(Long pedidoId, NotaFiscalAceita aceite) {
        Pedido pedido = this.buscarPedido(pedidoId);
        pedido.getNotaFiscal().registrarAceite(aceite);
        this.pedidoRepository.update(pedido);
        log.info("[NFE] Nota de venda do pedido ID={} aceita pelo emissor: documento={} status={}",
                pedidoId, aceite.idDocumento(), pedido.getNotaFiscal().getStatus());
    }

    private Pedido buscarPedido(Long pedidoId) {
        try {
            return this.pedidoRepository.findById(pedidoId);
        } catch (NoSuchElementException e) {
            throw new ResourceNotFoundException("Não foi possível encontrar um pedido com o id " + pedidoId);
        }
    }
}
