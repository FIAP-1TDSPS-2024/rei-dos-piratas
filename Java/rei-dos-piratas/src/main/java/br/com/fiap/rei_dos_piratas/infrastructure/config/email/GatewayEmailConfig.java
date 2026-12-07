package br.com.fiap.rei_dos_piratas.infrastructure.config.email;

import br.com.fiap.rei_dos_piratas.domain.gateway.GatewayEmail;
import br.com.fiap.rei_dos_piratas.domain.gateway.RenderizadorEmail;
import br.com.fiap.rei_dos_piratas.infrastructure.external_interface.email.GatewayEmailSmtp;
import br.com.fiap.rei_dos_piratas.infrastructure.external_interface.email.RenderizadorEmailThymeleaf;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.javamail.JavaMailSender;
import org.thymeleaf.ITemplateEngine;

@Configuration
public class GatewayEmailConfig {

    /** O JavaMailSender e montado pelo Spring Boot a partir de spring.mail.* (EMAIL_HOST, EMAIL_USERNAME...). */
    @Bean
    public GatewayEmail gatewayEmail(JavaMailSender mailSender,
                                     @Value("${app.email.remetente}") String remetente,
                                     @Value("${app.email.nome-remetente}") String nomeRemetente) {
        return new GatewayEmailSmtp(mailSender, remetente, nomeRemetente);
    }

    /** Usa o mesmo motor Thymeleaf das telas; os modelos ficam em templates/email/. */
    @Bean
    public RenderizadorEmail renderizadorEmail(ITemplateEngine templateEngine,
                                               @Value("${app.email.url-loja}") String urlLoja) {
        return new RenderizadorEmailThymeleaf(templateEngine, urlLoja);
    }
}
