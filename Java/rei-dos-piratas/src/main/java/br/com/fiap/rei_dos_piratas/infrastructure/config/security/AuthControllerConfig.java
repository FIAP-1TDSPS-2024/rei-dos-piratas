package br.com.fiap.rei_dos_piratas.infrastructure.config.security;

import br.com.fiap.rei_dos_piratas.domain.repository.ContaRepository;
import br.com.fiap.rei_dos_piratas.application.service.*;
import br.com.fiap.rei_dos_piratas.application.service.impl.AutenticacaoServiceImpl;
import br.com.fiap.rei_dos_piratas.application.service.impl.ConfirmacaoEmailServiceImpl;
import br.com.fiap.rei_dos_piratas.domain.gateway.ExecutorTransacional;
import br.com.fiap.rei_dos_piratas.domain.repository.TokenUsuarioRepository;
import org.springframework.beans.factory.annotation.Value;
import br.com.fiap.rei_dos_piratas.application.service.impl.LoginExternoServiceImpl;
import br.com.fiap.rei_dos_piratas.domain.repository.ClienteRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.LoginExternoPendenteRepository;
import br.com.fiap.rei_dos_piratas.interfaces.controller.LoginExternoController;
import br.com.fiap.rei_dos_piratas.interfaces.controller.impl.LoginExternoControllerImpl;
import br.com.fiap.rei_dos_piratas.interfaces.controller.AuthController;
import br.com.fiap.rei_dos_piratas.interfaces.controller.impl.AuthControllerImpl;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import br.com.fiap.rei_dos_piratas.domain.repository.SessaoRepository;
import java.time.Clock;

@Configuration
public class AuthControllerConfig {
    @Bean
    public Clock authClock() { return Clock.systemUTC(); }

    @Bean
    public AutenticacaoService autenticacaoService(ContaRepository contas, SenhaService senhas,
                                                  TokenAcessoService tokens, ClienteService clientes,
                                                  SessaoRepository sessoes, RefreshTokenService refreshTokens, Clock clock) {
        return new AutenticacaoServiceImpl(contas, senhas, tokens, clientes, sessoes, refreshTokens, clock);
    }

    @Bean
    public AuthController authController(AutenticacaoService autenticacao, UsuarioAtualService usuarioAtual,
                                         ConfirmacaoEmailService confirmacaoEmail,
                                         br.com.fiap.rei_dos_piratas.application.service.RedefinicaoSenhaService redefinicaoSenha) {
        return new AuthControllerImpl(autenticacao, usuarioAtual, confirmacaoEmail, redefinicaoSenha);
    }

    /** "Esqueci minha senha" do cliente: link para a loja (APP_URL_LOJA), 60 min, uso unico. */
    @Bean
    public br.com.fiap.rei_dos_piratas.application.service.RedefinicaoSenhaService redefinicaoSenhaService(
            ClienteRepository clientes, TokenUsuarioRepository tokens, SessaoRepository sessoes, SenhaService senhas,
            EmailService emails, jakarta.validation.Validator validator, ExecutorTransacional executor, Clock clock,
            @Value("${app.email.url-loja}") String urlLoja) {
        return new br.com.fiap.rei_dos_piratas.application.service.impl.RedefinicaoSenhaServiceImpl(
                clientes, tokens, sessoes, senhas, emails, validator, executor, clock, urlLoja);
    }

    /** O link do e-mail aponta para a loja (APP_URL_LOJA); instantes em UTC, como as sessoes. */
    @Bean
    public ConfirmacaoEmailService confirmacaoEmailService(ClienteService clienteService, ClienteRepository clientes,
                                                           TokenUsuarioRepository tokens, EmailService emails,
                                                           ExecutorTransacional executor, Clock clock,
                                                           @Value("${app.email.url-loja}") String urlLoja) {
        return new ConfirmacaoEmailServiceImpl(clienteService, clientes, tokens, emails, executor, clock, urlLoja);
    }

    @Bean
    public LoginExternoService loginExternoService(ContaRepository contas, ClienteRepository clientes,
                                                   LoginExternoPendenteRepository pendentes,
                                                   AutenticacaoService autenticacao, SenhaService senhas,
                                                   TokenAcessoService tokens, SessaoRepository sessoes,
                                                   RefreshTokenService refreshTokens, Clock clock) {
        return new LoginExternoServiceImpl(contas, clientes, pendentes, autenticacao, senhas, tokens, sessoes,
                refreshTokens, clock);
    }

    @Bean
    public LoginExternoController loginExternoController(LoginExternoService loginExterno) {
        return new LoginExternoControllerImpl(loginExterno);
    }
}
