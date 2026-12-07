package br.com.fiap.rei_dos_piratas.application.service.impl;

import br.com.fiap.rei_dos_piratas.application.service.EmailService;
import br.com.fiap.rei_dos_piratas.domain.entity.Email;
import br.com.fiap.rei_dos_piratas.domain.entity.SolicitacaoEmail;
import br.com.fiap.rei_dos_piratas.domain.gateway.ExecutorTransacional;
import br.com.fiap.rei_dos_piratas.domain.gateway.GatewayEmail;
import br.com.fiap.rei_dos_piratas.domain.gateway.RenderizadorEmail;
import br.com.fiap.rei_dos_piratas.domain.repository.EmailRepository;
import br.com.fiap.rei_dos_piratas.domain.exceptions.ValidacaoException;
import br.com.fiap.rei_dos_piratas.domain.gateway.MensagemEmail;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
public class EmailServiceImpl implements EmailService {

    private final EmailRepository repository;
    private final GatewayEmail gatewayEmail;
    private final RenderizadorEmail renderizador;
    private final ExecutorTransacional executor;
    private final Validator validator;
    private final Clock relogio;

    public EmailServiceImpl(EmailRepository repository, GatewayEmail gatewayEmail, RenderizadorEmail renderizador,
                            ExecutorTransacional executor, Validator validator, Clock relogio) {
        this.repository = repository;
        this.gatewayEmail = gatewayEmail;
        this.renderizador = renderizador;
        this.executor = executor;
        this.validator = validator;
        this.relogio = relogio;
    }

    /**
     * T1 grava o e-mail → envio pelo provedor fora de transacao → T2 rele e registra a data do envio.
     * Falha do provedor deixa o e-mail gravado sem data de envio e sobe para quem chamou.
     */
    @Override
    public Email enviar(SolicitacaoEmail solicitacao) {
        String html = renderizador.renderizar(solicitacao.tipo(), variaveisDoModelo(solicitacao));
        Email email = Email.novo(solicitacao.destinatario(), solicitacao.tipo(), solicitacao.assunto(), html,
                !solicitacao.anexos().isEmpty(), solicitacao.pedidoId());
        validar(email);

        Email gravado = executor.emTransacao(() -> repository.salvar(email));
        log.info("[EMAIL] Enviando e-mail ID={} tipo={} anexos={}", gravado.getId(), gravado.getTipo(),
                solicitacao.anexos().size());
        try {
            gatewayEmail.enviar(new MensagemEmail(gravado.getEnderecoDestino(), gravado.getAssunto(), html,
                    solicitacao.anexos()));
        } catch (RuntimeException e) {
            log.error("[EMAIL] Falha ao enviar e-mail ID={} tipo={}", gravado.getId(), gravado.getTipo());
            throw e;
        }

        Email enviado = executor.emTransacao(() -> {
            Email relido = repository.findById(gravado.getId());
            if (!relido.foiEnviado()) {
                relido.registrarEnvio(LocalDateTime.now(relogio));
            }
            return repository.salvar(relido);
        });
        log.info("[EMAIL] E-mail ID={} enviado", enviado.getId());
        return enviado;
    }

    private Map<String, Object> variaveisDoModelo(SolicitacaoEmail solicitacao) {
        Map<String, Object> variaveis = new HashMap<>(solicitacao.variaveis());
        if (solicitacao.destinatario() != null) {
            variaveis.put("nome", solicitacao.destinatario().getNomeCompleto());
        }
        return variaveis;
    }

    private void validar(Email email) {
        Set<ConstraintViolation<Email>> violacoes = validator.validate(email);
        if (!violacoes.isEmpty()) {
            log.warn("[EMAIL] Validação falhou para e-mail tipo={} - {} violação(ões)", email.getTipo(), violacoes.size());
            Map<String, String> erros = violacoes.stream()
                    .collect(Collectors.toMap(v -> v.getPropertyPath().toString(), ConstraintViolation::getMessage,
                            (m1, m2) -> m1));
            throw new ValidacaoException(erros);
        }
    }
}
