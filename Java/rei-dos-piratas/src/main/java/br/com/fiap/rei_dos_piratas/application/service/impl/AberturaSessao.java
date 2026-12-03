package br.com.fiap.rei_dos_piratas.application.service.impl;

import br.com.fiap.rei_dos_piratas.application.service.AutenticacaoService;
import br.com.fiap.rei_dos_piratas.application.service.RefreshTokenService;
import br.com.fiap.rei_dos_piratas.application.service.TokenAcessoService;
import br.com.fiap.rei_dos_piratas.domain.entity.Conta;
import br.com.fiap.rei_dos_piratas.domain.entity.Sessao;
import br.com.fiap.rei_dos_piratas.domain.repository.SessaoRepository;
import org.slf4j.Logger;

import java.time.Clock;
import java.time.Duration;
import java.time.temporal.ChronoUnit;
import java.util.Set;
import java.util.UUID;

/**
 * Abre a sessao persistida e emite JWT + refresh token para uma conta ja autenticada.
 * Compartilhada pelo login por senha e pelo login externo; quem chama ja conferiu a credencial.
 * O log sai no logger do caso de uso que abriu a sessao.
 */
class AberturaSessao {
    private static final Duration VALIDADE_SESSAO = Duration.ofDays(7);

    private final SessaoRepository sessoes;
    private final RefreshTokenService refreshTokens;
    private final TokenAcessoService tokens;
    private final Clock clock;
    private final Logger log;

    AberturaSessao(SessaoRepository sessoes, RefreshTokenService refreshTokens, TokenAcessoService tokens, Clock clock,
                   Logger log) {
        this.log = log;
        this.sessoes = sessoes;
        this.refreshTokens = refreshTokens;
        this.tokens = tokens;
        this.clock = clock;
    }

    AutenticacaoService.Resultado abrir(Conta conta, String origem) {
        UUID id = UUID.randomUUID();
        String refresh = refreshTokens.gerar(id);
        var agora = clock.instant().truncatedTo(ChronoUnit.MICROS);
        Sessao sessao = new Sessao(id, conta.identidade(), agora, agora.plus(VALIDADE_SESSAO),
                null, refreshTokens.hash(refresh), Set.of());
        sessoes.salvar(sessao);
        log.info("[SESSAO] Sessao aberta - sessaoId={}, usuarioId={}, tipoConta={}, origem={}, expiraEm={}",
                id, conta.identidade().id(), conta.identidade().tipo(), origem, sessao.getExpiraEm());
        return resultado(conta, sessao, refresh);
    }

    AutenticacaoService.Resultado resultado(Conta conta, Sessao sessao, String refresh) {
        return new AutenticacaoService.Resultado(tokens.emitir(conta, sessao), conta, refresh, sessao.getExpiraEm());
    }
}
