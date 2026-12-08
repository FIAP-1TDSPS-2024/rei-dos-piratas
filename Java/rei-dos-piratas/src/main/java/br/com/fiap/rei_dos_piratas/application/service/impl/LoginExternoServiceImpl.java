package br.com.fiap.rei_dos_piratas.application.service.impl;

import br.com.fiap.rei_dos_piratas.application.service.AutenticacaoService;
import br.com.fiap.rei_dos_piratas.application.service.LoginExternoService;
import br.com.fiap.rei_dos_piratas.application.service.RefreshTokenService;
import br.com.fiap.rei_dos_piratas.application.service.SenhaService;
import br.com.fiap.rei_dos_piratas.application.service.TokenAcessoService;
import br.com.fiap.rei_dos_piratas.domain.Enum.EtapaLoginExterno;
import br.com.fiap.rei_dos_piratas.domain.Enum.TipoConta;
import br.com.fiap.rei_dos_piratas.domain.entity.Cliente;
import br.com.fiap.rei_dos_piratas.domain.entity.Conta;
import br.com.fiap.rei_dos_piratas.domain.entity.IdentidadeExterna;
import br.com.fiap.rei_dos_piratas.domain.entity.LoginExternoPendente;
import br.com.fiap.rei_dos_piratas.domain.exceptions.CredenciaisInvalidasException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.LoginExternoPendenteInvalidoException;
import br.com.fiap.rei_dos_piratas.domain.repository.ClienteRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.ContaRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.LoginExternoPendenteRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.SessaoRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.Optional;
import java.util.UUID;

/**
 * Nunca vincula por e-mail sem prova de posse: conta local com o mesmo e-mail so recebe o vinculo
 * depois da senha (evita tomada de conta por quem cadastrou o e-mail de outra pessoa).
 * Nada de e-mail, "sub" ou token em log; so ids.
 */
@Slf4j
public class LoginExternoServiceImpl implements LoginExternoService {
    private static final String ORIGEM_LOGIN = "LOGIN_EXTERNO";
    private static final String ORIGEM_VINCULO = "VINCULO_LOGIN_EXTERNO";

    private final ContaRepository contas;
    private final ClienteRepository clientes;
    private final LoginExternoPendenteRepository pendentes;
    private final AutenticacaoService autenticacao;
    private final SenhaService senhas;
    private final RefreshTokenService refreshTokens;
    private final Clock clock;
    private final AberturaSessao aberturaSessao;

    public LoginExternoServiceImpl(ContaRepository contas, ClienteRepository clientes,
                                   LoginExternoPendenteRepository pendentes, AutenticacaoService autenticacao,
                                   SenhaService senhas, TokenAcessoService tokens, SessaoRepository sessoes,
                                   RefreshTokenService refreshTokens, Clock clock) {
        this.contas = contas;
        this.clientes = clientes;
        this.pendentes = pendentes;
        this.autenticacao = autenticacao;
        this.senhas = senhas;
        this.refreshTokens = refreshTokens;
        this.clock = clock;
        this.aberturaSessao = new AberturaSessao(sessoes, refreshTokens, tokens, clock, log);
    }

    @Override
    @Transactional
    public Resultado entrar(IdentidadeExterna identidade) {
        identidade.exigirEmailVerificado();

        Optional<Conta> vinculada = contas.findByLoginExterno(identidade.vinculo());
        if (vinculada.isPresent()) {
            Conta conta = vinculada.get();
            conta.usuario().validarAcesso();
            log.info("[LOGIN-EXTERNO] Login por vinculo - provedor={}, usuarioId={}",
                    identidade.provedor(), conta.identidade().id());
            return new Autenticado(aberturaSessao.abrir(conta, ORIGEM_LOGIN));
        }

        Optional<Conta> mesmoEmail = contas.findByEmail(identidade.email());
        if (mesmoEmail.isEmpty()) {
            return iniciarPendente(EtapaLoginExterno.COMPLETAR_CADASTRO, identidade);
        }
        Conta conta = mesmoEmail.get();
        if (conta.identidade().tipo() != TipoConta.CLIENTE
                || ((Cliente) conta.usuario()).possuiLoginExterno()) {
            // Funcionario nao entra pelo Google; cliente ja vinculado a outra conta do provedor tambem nao.
            log.warn("[LOGIN-EXTERNO] Login recusado - e-mail de conta que nao aceita vinculo, tipoConta={}",
                    conta.identidade().tipo());
            throw new CredenciaisInvalidasException();
        }
        return iniciarPendente(EtapaLoginExterno.CONFIRMAR_VINCULO, identidade);
    }

    @Override
    @Transactional
    public IdentidadeExterna consultarPendente(String token, EtapaLoginExterno etapa) {
        return pendenteValido(token, etapa).getIdentidade();
    }

    @Override
    @Transactional
    public AutenticacaoService.Resultado concluirCadastro(String token, Cliente dados) {
        LoginExternoPendente pendente = pendenteValido(token, EtapaLoginExterno.COMPLETAR_CADASTRO);
        IdentidadeExterna identidade = pendente.getIdentidade();

        Cliente cliente = new Cliente(dados.getUsername(), dados.getNomeCompleto(), identidade.email(), null,
                dados.getDataNascimento(), dados.getSexo(), dados.getCpf(), dados.getCelular());
        cliente.vincular(identidade);
        // O provedor ja verificou o e-mail (exigirEmailVerificado no entrar).
        cliente.confirmarEmail(clock.instant());

        AutenticacaoService.Resultado resultado = autenticacao.cadastrar(cliente);
        pendentes.remover(pendente.getId());
        log.info("[LOGIN-EXTERNO] Cadastro concluido - provedor={}, pendenteId={}", identidade.provedor(), pendente.getId());
        return resultado;
    }

    @Override
    @Transactional
    public AutenticacaoService.Resultado confirmarVinculo(String token, String senha) {
        LoginExternoPendente pendente = pendenteValido(token, EtapaLoginExterno.CONFIRMAR_VINCULO);
        IdentidadeExterna identidade = pendente.getIdentidade();

        Conta conta = contas.findByEmail(identidade.email())
                .filter(c -> c.identidade().tipo() == TipoConta.CLIENTE)
                .orElseThrow(CredenciaisInvalidasException::new);
        Cliente cliente = (Cliente) conta.usuario();
        String hash = cliente.getSenha();
        if (senha == null || hash == null || !senhas.matches(senha, hash)) {
            log.warn("[LOGIN-EXTERNO] Vinculo recusado - senha invalida, pendenteId={}", pendente.getId());
            throw new CredenciaisInvalidasException();
        }
        cliente.validarAcesso();

        cliente.vincular(identidade);
        cliente.confirmarEmail(clock.instant());
        clientes.update(cliente);
        pendentes.remover(pendente.getId());
        log.info("[LOGIN-EXTERNO] Vinculo confirmado - provedor={}, usuarioId={}",
                identidade.provedor(), conta.identidade().id());
        return aberturaSessao.abrir(conta, ORIGEM_VINCULO);
    }

    private Pendente iniciarPendente(EtapaLoginExterno etapa, IdentidadeExterna identidade) {
        // O token carrega um id so para ter o mesmo formato do refresh; quem identifica o pendente e o hash.
        String token = refreshTokens.gerar(UUID.randomUUID());
        LoginExternoPendente pendente = LoginExternoPendente.iniciar(etapa, identidade, refreshTokens.hash(token),
                clock.instant());
        pendentes.salvar(pendente);
        log.info("[LOGIN-EXTERNO] Login pendente - provedor={}, etapa={}, pendenteId={}",
                identidade.provedor(), etapa, pendente.getId());
        return new Pendente(etapa, token, pendente.getExpiraEm());
    }

    private LoginExternoPendente pendenteValido(String token, EtapaLoginExterno etapa) {
        if (token == null || token.isBlank()) {
            throw new LoginExternoPendenteInvalidoException();
        }
        LoginExternoPendente pendente = pendentes.findByTokenHashParaAtualizar(refreshTokens.hash(token))
                .orElseThrow(LoginExternoPendenteInvalidoException::new);
        pendente.exigirValido(etapa, clock.instant());
        return pendente;
    }
}
