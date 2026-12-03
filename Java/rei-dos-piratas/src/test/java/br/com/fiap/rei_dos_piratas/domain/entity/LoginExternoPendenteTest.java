package br.com.fiap.rei_dos_piratas.domain.entity;

import br.com.fiap.rei_dos_piratas.domain.Enum.EtapaLoginExterno;
import br.com.fiap.rei_dos_piratas.domain.Enum.ProvedorIdentidade;
import br.com.fiap.rei_dos_piratas.domain.exceptions.LoginExternoPendenteInvalidoException;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.*;

class LoginExternoPendenteTest {

    private final Instant agora = Instant.parse("2026-12-03T12:00:00Z");
    private final IdentidadeExterna identidade =
            new IdentidadeExterna(ProvedorIdentidade.GOOGLE, "sub-1", "luffy@gmail.com", true, "Monkey D. Luffy");

    @Test
    void deveExpirarTrintaMinutosDepoisDeIniciado() {
        var pendente = LoginExternoPendente.iniciar(EtapaLoginExterno.COMPLETAR_CADASTRO, identidade, "hash", agora);

        assertThat(pendente.getExpiraEm()).isEqualTo(agora.plus(Duration.ofMinutes(30)));
        assertThat(pendente.getId()).isNotNull();
    }

    @Test
    void deveAceitarUsoDentroDoPrazoNaEtapaCerta() {
        var pendente = LoginExternoPendente.iniciar(EtapaLoginExterno.COMPLETAR_CADASTRO, identidade, "hash", agora);

        assertThatCode(() -> pendente.exigirValido(EtapaLoginExterno.COMPLETAR_CADASTRO, agora.plusSeconds(1799)))
                .doesNotThrowAnyException();
    }

    @Test
    void deveRecusarUsoNoLimiteDoPrazo() {
        var pendente = LoginExternoPendente.iniciar(EtapaLoginExterno.COMPLETAR_CADASTRO, identidade, "hash", agora);

        assertThatThrownBy(() -> pendente.exigirValido(EtapaLoginExterno.COMPLETAR_CADASTRO, agora.plusSeconds(1800)))
                .isInstanceOf(LoginExternoPendenteInvalidoException.class);
    }

    @Test
    void deveRecusarUsoEmOutraEtapa() {
        var pendente = LoginExternoPendente.iniciar(EtapaLoginExterno.CONFIRMAR_VINCULO, identidade, "hash", agora);

        assertThatThrownBy(() -> pendente.exigirValido(EtapaLoginExterno.COMPLETAR_CADASTRO, agora))
                .isInstanceOf(LoginExternoPendenteInvalidoException.class);
    }

    @Test
    void toStringNaoExpoeHashDoTokenNemDadosPessoais() {
        var pendente = LoginExternoPendente.iniciar(EtapaLoginExterno.COMPLETAR_CADASTRO, identidade, "hash-secreto", agora);

        assertThat(pendente.toString()).doesNotContain("hash-secreto", "luffy@gmail.com", "sub-1");
    }
}
