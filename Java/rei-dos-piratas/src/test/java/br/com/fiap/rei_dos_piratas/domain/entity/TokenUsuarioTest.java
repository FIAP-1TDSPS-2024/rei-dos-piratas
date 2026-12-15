package br.com.fiap.rei_dos_piratas.domain.entity;

import br.com.fiap.rei_dos_piratas.domain.Enum.FinalidadeToken;
import br.com.fiap.rei_dos_piratas.domain.exceptions.TokenInvalidoException;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TokenUsuarioTest {

    private static final Instant AGORA = Instant.parse("2026-12-08T13:00:00Z");
    private static final long CLIENTE_ID = 7L;

    private TokenEmitido emitir() {
        return TokenUsuario.emitir(CLIENTE_ID, FinalidadeToken.CONFIRMACAO_EMAIL, AGORA);
    }

    @Test
    void emitirGuardaSoOHashDoSegredo() {
        TokenEmitido emitido = emitir();

        assertThat(emitido.segredo()).isNotBlank();
        assertThat(emitido.token().getTokenHash())
                .isEqualTo(TokenUsuario.hash(emitido.segredo()))
                .isNotEqualTo(emitido.segredo());
        assertThat(emitido.token().getClienteId()).isEqualTo(CLIENTE_ID);
        assertThat(emitido.token().getFinalidade()).isEqualTo(FinalidadeToken.CONFIRMACAO_EMAIL);
        assertThat(emitido.token().getCriadoEm()).isEqualTo(AGORA);
        assertThat(emitido.token().getUsadoEm()).isNull();
    }

    @Test
    void segredoTemAoMenos256BitsEPodeIrNumaUrl() {
        String segredo = emitir().segredo();

        assertThat(segredo).matches("[A-Za-z0-9_-]{43,}");
    }

    @Test
    void cadaEmissaoGeraUmSegredoDiferente() {
        assertThat(emitir().segredo()).isNotEqualTo(emitir().segredo());
    }

    @Test
    void confirmacaoDeEmailValeVinteEQuatroHoras() {
        assertThat(FinalidadeToken.CONFIRMACAO_EMAIL.validade()).isEqualTo(Duration.ofHours(24));
        assertThat(emitir().token().getExpiraEm()).isEqualTo(AGORA.plus(Duration.ofHours(24)));
    }

    @Test
    void usarDentroDoPrazoMarcaComoUsado() {
        TokenUsuario token = emitir().token();

        token.usar(AGORA.plus(Duration.ofHours(23)));

        assertThat(token.getUsadoEm()).isEqualTo(AGORA.plus(Duration.ofHours(23)));
    }

    @Test
    void tokenNaoPodeSerUsadoDuasVezes() {
        TokenUsuario token = emitir().token();
        token.usar(AGORA.plusSeconds(60));

        assertThatThrownBy(() -> token.usar(AGORA.plusSeconds(120))).isInstanceOf(TokenInvalidoException.class);
    }

    @Test
    void tokenExpiradoERecusadoNoInstanteDoVencimento() {
        TokenUsuario token = emitir().token();

        assertThatThrownBy(() -> token.usar(AGORA.plus(Duration.ofHours(24))))
                .isInstanceOf(TokenInvalidoException.class);
        assertThat(token.getUsadoEm()).isNull();
    }

    @Test
    void tokenInvalidadoNaoPodeSerUsado() {
        TokenUsuario token = emitir().token();

        token.invalidar(AGORA.plusSeconds(30));

        assertThatThrownBy(() -> token.usar(AGORA.plusSeconds(60))).isInstanceOf(TokenInvalidoException.class);
    }

    @Test
    void invalidarTokenJaUsadoMantemOInstanteDeUso() {
        TokenUsuario token = emitir().token();
        token.usar(AGORA.plusSeconds(10));

        token.invalidar(AGORA.plusSeconds(60));

        assertThat(token.getUsadoEm()).isEqualTo(AGORA.plusSeconds(10));
    }

    @Test
    void emitidoHaMenosDeIndicaSeAEmissaoERecente() {
        TokenUsuario token = emitir().token();

        assertThat(token.emitidoHaMenosDe(Duration.ofMinutes(1), AGORA.plusSeconds(59))).isTrue();
        assertThat(token.emitidoHaMenosDe(Duration.ofMinutes(1), AGORA.plusSeconds(60))).isFalse();
    }

    @Test
    void hashDeSegredoVazioOuNuloERecusado() {
        assertThatThrownBy(() -> TokenUsuario.hash(null)).isInstanceOf(TokenInvalidoException.class);
        assertThatThrownBy(() -> TokenUsuario.hash("  ")).isInstanceOf(TokenInvalidoException.class);
    }

    @Test
    void hashEDeterministico() {
        assertThatCode(() -> TokenUsuario.hash("abc")).doesNotThrowAnyException();
        assertThat(TokenUsuario.hash("abc")).isEqualTo(TokenUsuario.hash("abc")).hasSize(64);
    }

    @Test
    void toStringNaoExpoeSegredoNemHash() {
        TokenEmitido emitido = emitir();

        assertThat(emitido.toString())
                .doesNotContain(emitido.segredo())
                .doesNotContain(emitido.token().getTokenHash());
        assertThat(emitido.token().toString()).doesNotContain(emitido.token().getTokenHash());
    }

    // --- redefinicao de senha: link curto ---

    @Test
    void tokenDeRedefinicaoDeSenhaValeSessentaMinutos() {
        TokenEmitido emitido = TokenUsuario.emitir(CLIENTE_ID, FinalidadeToken.REDEFINICAO_SENHA, AGORA);

        assertThat(emitido.token().getExpiraEm()).isEqualTo(AGORA.plus(Duration.ofMinutes(60)));
    }

    @Test
    void tokenDeRedefinicaoDeSenhaEAceitoAteOFimDaValidade() {
        TokenUsuario token = TokenUsuario.emitir(CLIENTE_ID, FinalidadeToken.REDEFINICAO_SENHA, AGORA).token();

        assertThatCode(() -> token.usar(AGORA.plus(Duration.ofMinutes(59)))).doesNotThrowAnyException();
    }

    @Test
    void tokenDeRedefinicaoDeSenhaERecusadoDepoisDeUmaHora() {
        TokenUsuario token = TokenUsuario.emitir(CLIENTE_ID, FinalidadeToken.REDEFINICAO_SENHA, AGORA).token();

        assertThatThrownBy(() -> token.usar(AGORA.plus(Duration.ofMinutes(60))))
                .isInstanceOf(TokenInvalidoException.class);
    }
}
