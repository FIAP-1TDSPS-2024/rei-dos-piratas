package br.com.fiap.rei_dos_piratas.application.service.impl;

import br.com.fiap.rei_dos_piratas.application.service.DevolucaoService;
import br.com.fiap.rei_dos_piratas.application.service.EfeitosRastreio;
import br.com.fiap.rei_dos_piratas.domain.entity.SolicitacaoEmail;
import br.com.fiap.rei_dos_piratas.application.service.EmailService;
import br.com.fiap.rei_dos_piratas.application.service.EventoExternoService;
import br.com.fiap.rei_dos_piratas.application.service.PedidoService;
import br.com.fiap.rei_dos_piratas.application.service.RastreioService;
import br.com.fiap.rei_dos_piratas.domain.Enum.OrigemEventoEnum;
import br.com.fiap.rei_dos_piratas.domain.entity.Devolucao;
import br.com.fiap.rei_dos_piratas.domain.entity.EventoExterno;
import br.com.fiap.rei_dos_piratas.domain.entity.EventoRastreio;
import br.com.fiap.rei_dos_piratas.domain.entity.Pedido;
import lombok.extern.slf4j.Slf4j;

import java.util.Optional;

@Slf4j
public class RastreioServiceImpl implements RastreioService {

    private final PedidoService pedidoService;

    private final DevolucaoService devolucaoService;

    private final EmailService emailService;

    private final EventoExternoService eventoExternoService;

    public RastreioServiceImpl(PedidoService pedidoService, DevolucaoService devolucaoService, EmailService emailService,
                               EventoExternoService eventoExternoService) {
        this.pedidoService = pedidoService;
        this.devolucaoService = devolucaoService;
        this.emailService = emailService;
        this.eventoExternoService = eventoExternoService;
    }

    /**
     * Idempotente pelo {@code EventoExterno} (origem MELHOR_ENVIO, chave envio + evento). Envio que não é de nenhum
     * pedido ou devolução nossa é concluído sem erro; falha ao aplicar marca o evento e sobe, para a fila entregar
     * de novo. O e-mail sai depois de o evento ser concluído e a falha dele não desfaz nada.
     */
    @Override
    public void processarEvento(EventoRastreio evento, String payload) {
        if (evento == null) {
            log.warn("[RASTREIO-EVENTO] Evento de rastreio nulo ignorado");
            return;
        }

        Optional<EventoExterno> registro = this.eventoExternoService.iniciarProcessamento(
                OrigemEventoEnum.MELHOR_ENVIO, evento.chaveIdempotencia(), evento.tipoOriginal(), payload);
        if (registro.isEmpty()) {
            return;
        }

        EfeitosRastreio efeitos;
        Long pedidoId;
        try {
            log.info("[RASTREIO-EVENTO] Processando evento {} do envio {}", evento.tipoOriginal(), evento.envio());
            Optional<Pedido> pedido = this.pedidoService.findByPedidoFrete(evento.envio());
            pedidoId = pedido.map(Pedido::getId).orElse(null);
            efeitos = this.aplicar(evento, pedido);
            this.eventoExternoService.concluir(registro.get().getId());
        } catch (RuntimeException e) {
            log.error("[RASTREIO-EVENTO] Falha ao processar o evento {} do envio {}",
                    evento.tipoOriginal(), evento.envio(), e);
            this.eventoExternoService.falhar(registro.get().getId());
            throw e;
        }

        if (efeitos.email() != null) {
            this.enviarEmail(pedidoId, efeitos.email());
        }
    }

    private EfeitosRastreio aplicar(EventoRastreio evento, Optional<Pedido> pedido) {
        if (pedido.isPresent()) {
            log.debug("Envio do pedido ID={} — status atual={}", pedido.get().getId(), pedido.get().getStatus());
            // Transacional e chamado pelo proxy: o e-mail devolvido sai depois do commit
            return this.pedidoService.rastreioPedidoWebhook(pedido.get(), evento);
        }

        Optional<Devolucao> devolucao = this.devolucaoService.findByPedidoFrete(evento.envio());
        if (devolucao.isPresent()) {
            log.debug("Envio da devolução ID={} — status atual={}", devolucao.get().getId(), devolucao.get().getStatus());
            this.devolucaoService.rastreioDevolucaoWebhook(devolucao.get(), evento);
            return EfeitosRastreio.NENHUM;
        }

        log.info("[RASTREIO-EVENTO] Nenhum pedido ou devolução para o envio {} no evento {}",
                evento.envio(), evento.tipoOriginal());
        return EfeitosRastreio.NENHUM;
    }

    /**
     * Falha no envio não sobe: o webhook seria repetido, mas o status já mudou e o e-mail não seria gerado de novo.
     * O e-mail fica gravado sem data de envio.
     */
    private void enviarEmail(Long pedidoId, SolicitacaoEmail email) {
        try {
            this.emailService.enviar(email);
            log.info("[EMAIL-RASTREIO] E-mail enviado - pedido ID={}, tipo={}", pedidoId, email.tipo());
        } catch (RuntimeException e) {
            log.error("[EMAIL-RASTREIO] Falha ao enviar e-mail - pedido ID={}, tipo={}, erro={}",
                    pedidoId, email.tipo(), e.getClass().getSimpleName());
        }
    }
}
