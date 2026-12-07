package br.com.fiap.rei_dos_piratas.infrastructure.config.email;

import br.com.fiap.rei_dos_piratas.application.service.EmailService;
import br.com.fiap.rei_dos_piratas.application.service.impl.EmailServiceImpl;
import br.com.fiap.rei_dos_piratas.domain.gateway.ExecutorTransacional;
import br.com.fiap.rei_dos_piratas.domain.gateway.GatewayEmail;
import br.com.fiap.rei_dos_piratas.domain.gateway.RenderizadorEmail;
import br.com.fiap.rei_dos_piratas.domain.repository.EmailRepository;
import jakarta.validation.Validator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

@Configuration
public class EmailServiceConfig {

    /** Data de envio no fuso da loja; o relogio nao e bean para nao conflitar com o authClock (UTC). */
    @Bean
    public EmailService emailService(EmailRepository repository, GatewayEmail gatewayEmail,
                                     RenderizadorEmail renderizador, ExecutorTransacional executor,
                                     Validator validator) {
        Clock relogio = Clock.system(ZoneId.of("America/Sao_Paulo"));
        return new EmailServiceImpl(repository, gatewayEmail, renderizador, executor, validator, relogio);
    }
}
