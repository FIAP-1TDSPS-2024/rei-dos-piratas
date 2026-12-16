package br.com.fiap.rei_dos_piratas.application.service.impl;

import br.com.fiap.rei_dos_piratas.application.service.CupomPedidoService;
import br.com.fiap.rei_dos_piratas.domain.entity.Cliente;
import br.com.fiap.rei_dos_piratas.domain.entity.Pedido;
import br.com.fiap.rei_dos_piratas.domain.entity.cupom.AplicacaoCupom;
import br.com.fiap.rei_dos_piratas.domain.entity.cupom.ContextoCupom;
import br.com.fiap.rei_dos_piratas.domain.entity.cupom.Cupom;
import br.com.fiap.rei_dos_piratas.domain.entity.cupom.UsoCupom;
import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import br.com.fiap.rei_dos_piratas.domain.repository.CupomRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.PedidoRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.UsoCupomRepository;
import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

@Slf4j
public class CupomPedidoServiceImpl implements CupomPedidoService {

    private static final ZoneId FUSO_LOJA = ZoneId.of("America/Sao_Paulo");
    private static final String LIMITE_DO_CLIENTE = "Você já usou este cupom o número máximo de vezes.";

    private final CupomRepository cupons;
    private final UsoCupomRepository usos;
    private final PedidoRepository pedidos;
    private final Clock clock;

    public CupomPedidoServiceImpl(CupomRepository cupons, UsoCupomRepository usos, PedidoRepository pedidos,
                                  Clock clock) {
        this.cupons = cupons;
        this.usos = usos;
        this.pedidos = pedidos;
        this.clock = clock;
    }

    @Override
    public void aplicar(Pedido pedido) {
        String informado = pedido.getCodigoCupom();
        if (informado == null || informado.isBlank()) {
            pedido.setCodigoCupom(null);
            return;
        }
        Cupom cupom = cupons.findByCodigo(Cupom.normalizarCodigo(informado))
                .orElseThrow(() -> new RegraDeNegocioException("Cupom não encontrado."));
        Instant agora = clock.instant();
        Cliente cliente = pedido.getCliente();
        AplicacaoCupom aplicacao = cupom.aplicar(contexto(pedido, cliente, agora), agora);
        if (atingiuLimiteDoCliente(cupom, cliente.getId())) {
            throw new RegraDeNegocioException(LIMITE_DO_CLIENTE);
        }
        pedido.aplicarCupom(cupom.getId(), cupom.getCodigo(), aplicacao);
        log.info("[CUPOM] Cupom ID={} aplicado ao pedido do cliente ID={}", cupom.getId(), cliente.getId());
    }

    private ContextoCupom contexto(Pedido pedido, Cliente cliente, Instant agora) {
        return ContextoCupom.builder()
                .itens(pedido.getProdutosAdicionados())
                .valorFrete(pedido.getValorFrete())
                .formaPagamento(pedido.getTipoPagamento())
                .ufEntrega(ufEntrega(pedido))
                .servicoEntrega(pedido.getServicoEntrega())
                .dataPedido(LocalDate.ofInstant(agora, FUSO_LOJA))
                .dataCadastroCliente(cliente.getDataCadastro())
                .dataNascimentoCliente(cliente.getDataNascimento())
                .pedidosAnterioresCliente(cliente.getId() == null ? 0 : pedidos.contarPedidosNaoCancelados(cliente.getId()))
                .emailConfirmadoCliente(cliente.emailConfirmado())
                .build();
    }

    private static String ufEntrega(Pedido pedido) {
        if (pedido.getEnderecoEntrega() == null || pedido.getEnderecoEntrega().getCidade() == null
                || pedido.getEnderecoEntrega().getCidade().getEstado() == null) {
            return null;
        }
        return pedido.getEnderecoEntrega().getCidade().getEstado().getSigla();
    }

    private boolean atingiuLimiteDoCliente(Cupom cupom, Long clienteId) {
        return cupom.getLimiteUsosPorCliente() != null
                && usos.contarUsosAtivos(cupom.getId(), clienteId) >= cupom.getLimiteUsosPorCliente();
    }

    @Override
    public void registrarUso(Pedido pedidoCriado) {
        Long cupomId = pedidoCriado.getCupomId();
        if (cupomId == null) {
            return;
        }
        // A reserva trava a linha do cupom até o commit: a contagem abaixo já vê o uso de outro pedido concorrente
        if (!cupons.reservarUso(cupomId)) {
            log.warn("[CUPOM] Cupom ID={} esgotou na reserva do pedido ID={}", cupomId, pedidoCriado.getId());
            throw new RegraDeNegocioException("O cupom esgotou.");
        }
        Long clienteId = pedidoCriado.getCliente().getId();
        if (atingiuLimiteDoCliente(cupons.findById(cupomId), clienteId)) {
            log.warn("[CUPOM] Cupom ID={} no limite do cliente ID={}", cupomId, clienteId);
            throw new RegraDeNegocioException(LIMITE_DO_CLIENTE);
        }
        usos.salvar(UsoCupom.registrar(cupomId, pedidoCriado.getId(), clienteId,
                pedidoCriado.getDescontoItens().add(pedidoCriado.getDescontoFrete()), clock.instant()));
        log.info("[CUPOM] Uso do cupom ID={} registrado no pedido ID={}", cupomId, pedidoCriado.getId());
    }

    @Override
    public void liberarUso(Long pedidoId) {
        usos.findByPedidoId(pedidoId).ifPresent(uso -> {
            if (uso.liberar(clock.instant())) {
                cupons.liberarUso(uso.getCupomId());
                usos.salvar(uso);
                log.info("[CUPOM] Uso do cupom ID={} liberado pelo cancelamento do pedido ID={}", uso.getCupomId(), pedidoId);
            }
        });
    }
}
