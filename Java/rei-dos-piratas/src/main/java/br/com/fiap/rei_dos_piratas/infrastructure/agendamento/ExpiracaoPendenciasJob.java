package br.com.fiap.rei_dos_piratas.infrastructure.agendamento;

import br.com.fiap.rei_dos_piratas.application.service.ConfirmacaoEmailService;
import br.com.fiap.rei_dos_piratas.application.service.PedidoService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Rotinas periódicas que resolvem o que ficou parado: pedidos de cartão sem cobrança (o Asaas não respondeu na
 * criação) e cadastros com e-mail nunca confirmado. Cada item é idempotente, então várias instâncias podem rodar.
 * O relógio deve estar no fuso em que {@code Pagamento.dataCriacao} e {@code Usuario.dataCadastro} são gravados.
 */
@Slf4j
public class ExpiracaoPendenciasJob {

    private final PedidoService pedidos;
    private final ConfirmacaoEmailService cadastros;
    private final Clock clock;
    private final Duration prazoPedidoCartao;
    private final int diasCadastroPendente;

    public ExpiracaoPendenciasJob(PedidoService pedidos, ConfirmacaoEmailService cadastros, Clock clock,
                                  Duration prazoPedidoCartao, int diasCadastroPendente) {
        this.pedidos = pedidos;
        this.cadastros = cadastros;
        this.clock = clock;
        this.prazoPedidoCartao = prazoPedidoCartao;
        this.diasCadastroPendente = diasCadastroPendente;
    }

    @Scheduled(initialDelayString = "${app.expiracao.atraso-inicial:PT2M}", fixedDelayString = "${app.expiracao.intervalo:PT10M}")
    public void expirarPedidosDeCartao() {
        int cancelados = this.pedidos.expirarPedidosDeCartaoSemCobranca(LocalDateTime.now(this.clock).minus(this.prazoPedidoCartao));
        if (cancelados > 0) {
            log.info("[EXPIRACAO] {} pedido(s) de cartão sem cobrança cancelado(s)", cancelados);
        }
    }

    @Scheduled(initialDelayString = "${app.expiracao.atraso-inicial:PT2M}", fixedDelayString = "${app.expiracao.intervalo:PT10M}")
    public void expirarCadastrosPendentes() {
        int apagados = this.cadastros.expirarCadastrosPendentes(LocalDate.now(this.clock).minusDays(this.diasCadastroPendente));
        if (apagados > 0) {
            log.info("[EXPIRACAO] {} cadastro(s) pendente(s) apagado(s)", apagados);
        }
    }
}
