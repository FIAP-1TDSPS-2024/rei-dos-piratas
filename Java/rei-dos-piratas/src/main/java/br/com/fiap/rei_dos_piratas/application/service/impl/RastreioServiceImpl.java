package br.com.fiap.rei_dos_piratas.application.service.impl;

import br.com.fiap.rei_dos_piratas.application.service.DevolucaoService;
import br.com.fiap.rei_dos_piratas.application.service.EfeitosRastreio;
import br.com.fiap.rei_dos_piratas.domain.entity.SolicitacaoEmail;
import br.com.fiap.rei_dos_piratas.application.service.EmailService;
import br.com.fiap.rei_dos_piratas.application.service.PedidoService;
import br.com.fiap.rei_dos_piratas.application.service.RastreioService;
import br.com.fiap.rei_dos_piratas.domain.entity.Devolucao;
import br.com.fiap.rei_dos_piratas.domain.entity.EventoRastreio;
import br.com.fiap.rei_dos_piratas.domain.entity.Pedido;
import lombok.extern.slf4j.Slf4j;

import java.util.Optional;
import java.util.UUID;

@Slf4j
public class RastreioServiceImpl implements RastreioService {

    private final PedidoService pedidoService;

    private final DevolucaoService devolucaoService;

    private final EmailService emailService;

    public RastreioServiceImpl(PedidoService pedidoService, DevolucaoService devolucaoService, EmailService emailService) {
        this.pedidoService = pedidoService;
        this.devolucaoService = devolucaoService;
        this.emailService = emailService;
    }

    @Override
    public void processarEvento(EventoRastreio evento) {
        log.info("Processando evento de rastreio: event={}, envio={}", evento.tipoOriginal(), evento.envio());

        Optional<Pedido> pedido = this.pedidoService.findByPedidoFrete(evento.envio());
        if (pedido.isPresent()) {
            log.debug("Envio do pedido ID={} — status atual={}", pedido.get().getId(), pedido.get().getStatus());
            EfeitosRastreio efeitos = this.pedidoService.rastreioPedidoWebhook(pedido.get(), evento);
            // Depois do commit (rastreioPedidoWebhook é transacional e chamado pelo proxy)
            if (efeitos.email() != null) {
                this.enviarEmail(pedido.get().getId(), efeitos.email());
            }
            return;
        }

        Optional<Devolucao> devolucao = this.devolucaoService.findByPedidoFrete(evento.envio());
        if (devolucao.isPresent()) {
            log.debug("Envio da devolução ID={} — status atual={}", devolucao.get().getId(), devolucao.get().getStatus());
            this.devolucaoService.rastreioDevolucaoWebhook(devolucao.get(), evento);
            return;
        }

        log.info("Nenhum pedido ou devolução para o envio {} no evento {}", evento.envio(), evento.tipoOriginal());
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
