package br.com.fiap.rei_dos_piratas.infrastructure.agendamento;

import br.com.fiap.rei_dos_piratas.application.service.ConfirmacaoEmailService;
import br.com.fiap.rei_dos_piratas.application.service.PedidoService;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class ExpiracaoPendenciasJobTest {

    /** 21/12/2026 01:30 em São Paulo (04:30 UTC): o dia na loja ainda é 21. */
    private static final ZoneId SAO_PAULO = ZoneId.of("America/Sao_Paulo");
    private static final Clock RELOGIO = Clock.fixed(Instant.parse("2026-12-21T04:30:00Z"), SAO_PAULO);

    private final PedidoService pedidos = mock(PedidoService.class);
    private final ConfirmacaoEmailService cadastros = mock(ConfirmacaoEmailService.class);
    private final ExpiracaoPendenciasJob job =
            new ExpiracaoPendenciasJob(pedidos, cadastros, RELOGIO, Duration.ofMinutes(30), 7);

    @Test
    void expiraPedidosDeCartaoCriadosAntesDoPrazo() {
        job.expirarPedidosDeCartao();

        verify(pedidos).expirarPedidosDeCartaoSemCobranca(LocalDateTime.of(2026, 12, 21, 1, 0));
    }

    @Test
    void expiraCadastrosPendentesFeitosAntesDoPrazoEmDias() {
        job.expirarCadastrosPendentes();

        verify(cadastros).expirarCadastrosPendentes(LocalDate.of(2026, 12, 14));
    }
}
