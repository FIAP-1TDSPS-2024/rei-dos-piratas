package br.com.fiap.rei_dos_piratas.application.service.impl;

import br.com.fiap.rei_dos_piratas.application.service.EmailService;
import br.com.fiap.rei_dos_piratas.application.service.RedefinicaoSenhaService;
import br.com.fiap.rei_dos_piratas.application.service.SenhaService;
import br.com.fiap.rei_dos_piratas.domain.Enum.FinalidadeToken;
import br.com.fiap.rei_dos_piratas.domain.Enum.TipoConta;
import br.com.fiap.rei_dos_piratas.domain.Enum.TipoEmailEnum;
import br.com.fiap.rei_dos_piratas.domain.entity.Cliente;
import br.com.fiap.rei_dos_piratas.domain.entity.IdentidadeConta;
import br.com.fiap.rei_dos_piratas.domain.entity.SolicitacaoEmail;
import br.com.fiap.rei_dos_piratas.domain.entity.TokenEmitido;
import br.com.fiap.rei_dos_piratas.domain.entity.TokenUsuario;
import br.com.fiap.rei_dos_piratas.domain.entity.Usuario;
import br.com.fiap.rei_dos_piratas.domain.exceptions.TokenInvalidoException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.ValidacaoException;
import br.com.fiap.rei_dos_piratas.domain.gateway.ExecutorTransacional;
import br.com.fiap.rei_dos_piratas.domain.repository.ClienteRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.SessaoRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.TokenUsuarioRepository;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * "Esqueci minha senha" do cliente. O link (segredo do TokenUsuario, 60 min, uso unico) vai por e-mail fora de
 * transacao; o banco guarda so o hash. A troca encerra todas as sessoes e confirma o e-mail pendente (abrir o link
 * prova a posse do e-mail). Nada de e-mail, segredo, hash ou senha em log: so o clienteId.
 */
@Slf4j
public class RedefinicaoSenhaServiceImpl implements RedefinicaoSenhaService {
    static final Duration INTERVALO_MINIMO_REENVIO = Duration.ofMinutes(1);
    static final String ASSUNTO = "Redefinição de senha";
    private static final FinalidadeToken FINALIDADE = FinalidadeToken.REDEFINICAO_SENHA;

    private final ClienteRepository clientes;
    private final TokenUsuarioRepository tokens;
    private final SessaoRepository sessoes;
    private final SenhaService senhas;
    private final EmailService emails;
    private final Validator validator;
    private final ExecutorTransacional executor;
    private final Clock clock;
    private final String urlRedefinicao;

    public RedefinicaoSenhaServiceImpl(ClienteRepository clientes, TokenUsuarioRepository tokens, SessaoRepository sessoes,
                                       SenhaService senhas, EmailService emails, Validator validator,
                                       ExecutorTransacional executor, Clock clock, String urlLoja) {
        this.clientes = clientes;
        this.tokens = tokens;
        this.sessoes = sessoes;
        this.senhas = senhas;
        this.emails = emails;
        this.validator = validator;
        this.executor = executor;
        this.clock = clock;
        String base = urlLoja.endsWith("/") ? urlLoja.substring(0, urlLoja.length() - 1) : urlLoja;
        this.urlRedefinicao = base + "/web/senha/redefinir?token=";
    }

    @Override
    public void solicitar(String email) {
        if (email == null || email.isBlank()) {
            return;
        }
        Optional<Cliente> conta = executor.emTransacao(() ->
                Optional.ofNullable(clientes.findByEmail(Usuario.normalizarEmail(email))).filter(Cliente::isUsuarioAtivo));
        if (conta.isEmpty()) {
            log.info("[REDEFINICAO-SENHA] Pedido ignorado - conta inexistente ou excluida");
            return;
        }
        Cliente cliente = conta.get();
        boolean recente = tokens.findMaisRecente(cliente.getId(), FINALIDADE)
                .filter(t -> t.emitidoHaMenosDe(INTERVALO_MINIMO_REENVIO, clock.instant()))
                .isPresent();
        if (recente) {
            log.info("[REDEFINICAO-SENHA] Pedido ignorado - link enviado ha menos de {}s - clienteId={}",
                    INTERVALO_MINIMO_REENVIO.toSeconds(), cliente.getId());
            return;
        }
        enviarLink(cliente);
    }

    @Override
    public boolean linkValido(String segredo) {
        if (segredo == null || segredo.isBlank()) {
            return false;
        }
        String hash = TokenUsuario.hash(segredo);
        Instant agora = clock.instant();
        return executor.emTransacao(() -> tokens.findByHashParaAtualizar(hash)
                .filter(t -> t.getFinalidade() == FINALIDADE)
                .filter(t -> t.getUsadoEm() == null && agora.isBefore(t.getExpiraEm()))
                .isPresent());
    }

    @Override
    public void redefinir(String segredo, String novaSenha) {
        String hash;
        try {
            hash = TokenUsuario.hash(segredo);
        } catch (TokenInvalidoException e) {
            log.warn("[REDEFINICAO-SENHA] Link recusado - motivo=VAZIO");
            throw e;
        }
        // A senha e conferida antes: senha fora da regra nao gasta o link.
        validarSenha(novaSenha);
        executor.emTransacaoSemRetorno(() -> {
            TokenUsuario token = tokens.findByHashParaAtualizar(hash)
                    .filter(t -> t.getFinalidade() == FINALIDADE)
                    .orElseThrow(() -> {
                        log.warn("[REDEFINICAO-SENHA] Link recusado - motivo=DESCONHECIDO");
                        return new TokenInvalidoException();
                    });
            Instant agora = clock.instant();
            try {
                token.usar(agora);
            } catch (TokenInvalidoException e) {
                log.warn("[REDEFINICAO-SENHA] Link recusado - clienteId={}, motivo={}",
                        token.getClienteId(), token.getUsadoEm() != null ? "USADO" : "EXPIRADO");
                throw e;
            }
            Cliente cliente = clientes.findById(token.getClienteId());
            if (!cliente.isUsuarioAtivo()) {
                log.warn("[REDEFINICAO-SENHA] Link recusado - clienteId={}, motivo=CONTA_EXCLUIDA", cliente.getId());
                throw new TokenInvalidoException();
            }
            tokens.salvar(token);
            invalidarAbertos(cliente.getId(), agora);
            cliente.setSenha(senhas.encode(novaSenha));
            cliente.confirmarEmail(agora);
            clientes.update(cliente);
            // Por ultimo: o update em lote das sessoes limpa o contexto de persistencia.
            sessoes.revogarTodas(new IdentidadeConta(TipoConta.CLIENTE, cliente.getId()), agora);
            log.info("[REDEFINICAO-SENHA] Senha redefinida e sessoes encerradas - clienteId={}", cliente.getId());
        });
    }

    /** Mesma regra da senha do cadastro (Bean Validation do Usuario), sem o valor informado na mensagem. */
    private void validarSenha(String novaSenha) {
        if (novaSenha == null || novaSenha.isBlank()) {
            throw new ValidacaoException(Map.of("senha", "Informe a nova senha"));
        }
        Set<ConstraintViolation<Cliente>> violacoes = validator.validateValue(Cliente.class, "senha", novaSenha);
        if (!violacoes.isEmpty()) {
            throw new ValidacaoException(Map.of("senha", violacoes.iterator().next().getMessage()));
        }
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
            emails.enviar(new SolicitacaoEmail(cliente, TipoEmailEnum.RECUPERACAO_SENHA, ASSUNTO, Map.of(
                    "linkRedefinicao", urlRedefinicao + segredo,
                    "validadeMinutos", FINALIDADE.validade().toMinutes())));
            log.info("[REDEFINICAO-SENHA] Link de redefinicao enviado - clienteId={}", cliente.getId());
        } catch (RuntimeException e) {
            // O cliente pode pedir outro link (depois do intervalo minimo).
            log.error("[REDEFINICAO-SENHA] Falha ao enviar o link de redefinicao - clienteId={}, erro={}",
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
