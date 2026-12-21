package br.com.fiap.rei_dos_piratas.application.service.impl;

import br.com.fiap.rei_dos_piratas.application.service.ClienteService;
import br.com.fiap.rei_dos_piratas.application.service.ConfirmacaoEmailService;
import br.com.fiap.rei_dos_piratas.application.service.EmailService;
import br.com.fiap.rei_dos_piratas.domain.Enum.FinalidadeToken;
import br.com.fiap.rei_dos_piratas.domain.Enum.TipoEmailEnum;
import br.com.fiap.rei_dos_piratas.domain.entity.Cliente;
import br.com.fiap.rei_dos_piratas.domain.entity.SolicitacaoEmail;
import br.com.fiap.rei_dos_piratas.domain.entity.TokenEmitido;
import br.com.fiap.rei_dos_piratas.domain.entity.TokenUsuario;
import br.com.fiap.rei_dos_piratas.domain.entity.Usuario;
import br.com.fiap.rei_dos_piratas.domain.exceptions.TokenInvalidoException;
import br.com.fiap.rei_dos_piratas.domain.gateway.ExecutorTransacional;
import br.com.fiap.rei_dos_piratas.domain.repository.ClienteRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.TokenUsuarioRepository;
import java.util.List;
import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;

/**
 * Cadastro com senha + confirmacao do e-mail. O cliente e criado pendente; o link (segredo do TokenUsuario)
 * vai por e-mail depois do commit e fora de transacao. Nada de e-mail, segredo ou hash em log: so o clienteId.
 */
@Slf4j
public class ConfirmacaoEmailServiceImpl implements ConfirmacaoEmailService {
    static final Duration INTERVALO_MINIMO_REENVIO = Duration.ofMinutes(1);
    static final String ASSUNTO = "Confirme seu e-mail";
    private static final FinalidadeToken FINALIDADE = FinalidadeToken.CONFIRMACAO_EMAIL;

    private final ClienteService clienteService;
    private final ClienteRepository clientes;
    private final TokenUsuarioRepository tokens;
    private final EmailService emails;
    private final ExecutorTransacional executor;
    private final Clock clock;
    private final String urlConfirmacao;

    public ConfirmacaoEmailServiceImpl(ClienteService clienteService, ClienteRepository clientes,
                                       TokenUsuarioRepository tokens, EmailService emails,
                                       ExecutorTransacional executor, Clock clock, String urlLoja) {
        this.clienteService = clienteService;
        this.clientes = clientes;
        this.tokens = tokens;
        this.emails = emails;
        this.executor = executor;
        this.clock = clock;
        String base = urlLoja.endsWith("/") ? urlLoja.substring(0, urlLoja.length() - 1) : urlLoja;
        this.urlConfirmacao = base + "/web/cadastro/confirmar?token=";
    }

    @Override
    public int expirarCadastrosPendentes(java.time.LocalDate limite) {
        List<Long> ids = clientes.findPendentesCadastradosAntes(limite);
        if (ids.isEmpty()) {
            return 0;
        }
        log.info("[CONFIRMACAO-EMAIL] {} cadastro(s) pendente(s) para expirar", ids.size());
        int apagados = 0;
        for (Long clienteId : ids) {
            try {
                if (Boolean.TRUE.equals(executor.emTransacao(() -> excluirSeAindaPendente(clienteId)))) {
                    apagados++;
                    log.info("[CONFIRMACAO-EMAIL] Cadastro pendente apagado - clienteId={}", clienteId);
                }
            } catch (RuntimeException e) {
                log.error("[CONFIRMACAO-EMAIL] Falha ao apagar cadastro pendente - clienteId={}, erro={}",
                        clienteId, e.getClass().getSimpleName());
            }
        }
        return apagados;
    }

    private boolean excluirSeAindaPendente(Long clienteId) {
        Cliente cliente;
        try {
            cliente = clientes.findById(clienteId);
        } catch (java.util.NoSuchElementException e) {
            return false;
        }
        if (cliente.getEmailConfirmadoEm() != null) {
            log.info("[CONFIRMACAO-EMAIL] Cadastro confirmado antes da expiracao - clienteId={}", clienteId);
            return false;
        }
        return clientes.excluirCadastroPendente(clienteId);
    }

    @Override
    public Cliente cadastrar(Cliente cliente) {
        // ClienteService.create confirma a propria transacao antes do envio.
        Cliente criado = clienteService.create(cliente);
        log.info("[CONFIRMACAO-EMAIL] Cliente cadastrado aguardando confirmacao - clienteId={}", criado.getId());
        enviarLink(criado);
        return criado;
    }

    @Override
    public void confirmar(String segredo) {
        String hash;
        try {
            hash = TokenUsuario.hash(segredo);
        } catch (TokenInvalidoException e) {
            log.warn("[CONFIRMACAO-EMAIL] Link de confirmacao recusado - motivo=VAZIO");
            throw e;
        }
        executor.emTransacaoSemRetorno(() -> {
            TokenUsuario token = tokens.findByHashParaAtualizar(hash)
                    .filter(t -> t.getFinalidade() == FINALIDADE)
                    .orElseThrow(() -> {
                        log.warn("[CONFIRMACAO-EMAIL] Link de confirmacao recusado - motivo=DESCONHECIDO");
                        return new TokenInvalidoException();
                    });
            Instant agora = clock.instant();
            try {
                token.usar(agora);
            } catch (TokenInvalidoException e) {
                log.warn("[CONFIRMACAO-EMAIL] Link de confirmacao recusado - clienteId={}, motivo={}",
                        token.getClienteId(), token.getUsadoEm() != null ? "USADO" : "EXPIRADO");
                throw e;
            }
            tokens.salvar(token);
            invalidarAbertos(token.getClienteId(), agora);
            Cliente cliente = clientes.findById(token.getClienteId());
            cliente.confirmarEmail(agora);
            clientes.update(cliente);
            log.info("[CONFIRMACAO-EMAIL] E-mail confirmado - clienteId={}", cliente.getId());
        });
    }

    @Override
    public void reenviar(String email) {
        if (email == null || email.isBlank()) {
            return;
        }
        Optional<Cliente> pendente = executor.emTransacao(() ->
                Optional.ofNullable(clientes.findByEmail(Usuario.normalizarEmail(email)))
                        .filter(c -> c.isUsuarioAtivo() && !c.emailConfirmado()));
        if (pendente.isEmpty()) {
            log.info("[CONFIRMACAO-EMAIL] Reenvio ignorado - conta inexistente, excluida ou ja confirmada");
            return;
        }
        Cliente cliente = pendente.get();
        boolean recente = tokens.findMaisRecente(cliente.getId(), FINALIDADE)
                .filter(t -> t.emitidoHaMenosDe(INTERVALO_MINIMO_REENVIO, clock.instant()))
                .isPresent();
        if (recente) {
            log.info("[CONFIRMACAO-EMAIL] Reenvio ignorado - link enviado ha menos de {}s - clienteId={}",
                    INTERVALO_MINIMO_REENVIO.toSeconds(), cliente.getId());
            return;
        }
        enviarLink(cliente);
    }

    private void enviarLink(Cliente cliente) {
        String segredo = executor.emTransacao(() -> {
            Instant agora = clock.instant();
            invalidarAbertos(cliente.getId(), agora);
            TokenEmitido emitido = TokenUsuario.emitir(cliente.getId(), FINALIDADE, agora);
            tokens.salvar(emitido.token());
            return emitido.segredo();
        });
        try {
            emails.enviar(new SolicitacaoEmail(cliente, TipoEmailEnum.CONFIRMACAO_EMAIL, ASSUNTO, Map.of(
                    "linkConfirmacao", urlConfirmacao + segredo,
                    "validadeHoras", FINALIDADE.validade().toHours())));
            log.info("[CONFIRMACAO-EMAIL] Link de confirmacao enviado - clienteId={}", cliente.getId());
        } catch (RuntimeException e) {
            // O cliente ja foi gravado: a falha do envio nao desfaz o cadastro; ele pode pedir outro link.
            log.error("[CONFIRMACAO-EMAIL] Falha ao enviar o link de confirmacao - clienteId={}, erro={}",
                    cliente.getId(), e.getClass().getSimpleName());
        }
    }

    private void invalidarAbertos(Long clienteId, Instant agora) {
        for (TokenUsuario aberto : tokens.findNaoUsados(clienteId, FINALIDADE)) {
            aberto.invalidar(agora);
            tokens.salvar(aberto);
        }
    }
}
