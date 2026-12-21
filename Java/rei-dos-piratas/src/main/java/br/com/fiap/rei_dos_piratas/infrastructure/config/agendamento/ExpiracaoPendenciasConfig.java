package br.com.fiap.rei_dos_piratas.infrastructure.config.agendamento;

import br.com.fiap.rei_dos_piratas.application.service.ConfirmacaoEmailService;
import br.com.fiap.rei_dos_piratas.application.service.PedidoService;
import br.com.fiap.rei_dos_piratas.infrastructure.agendamento.ExpiracaoPendenciasJob;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.Duration;
import java.time.ZoneId;

/** Liga as rotinas de expiração (desligadas nos testes por {@code app.expiracao.enabled=false}). */
@Configuration
@ConditionalOnProperty(name = "app.expiracao.enabled", havingValue = "true", matchIfMissing = true)
public class ExpiracaoPendenciasConfig {

    @Bean
    public ExpiracaoPendenciasJob expiracaoPendenciasJob(PedidoService pedidoService,
                                                        ConfirmacaoEmailService confirmacaoEmailService,
                                                        Clock clock,
                                                        @Value("${app.expiracao.pedido-cartao-minutos:30}") long minutosPedidoCartao,
                                                        @Value("${app.expiracao.cadastro-pendente-dias:7}") int diasCadastroPendente) {
        // Pagamento.dataCriacao e Usuario.dataCadastro são gravados no fuso da JVM
        return new ExpiracaoPendenciasJob(pedidoService, confirmacaoEmailService, clock.withZone(ZoneId.systemDefault()),
                Duration.ofMinutes(minutosPedidoCartao), diasCadastroPendente);
    }
}
