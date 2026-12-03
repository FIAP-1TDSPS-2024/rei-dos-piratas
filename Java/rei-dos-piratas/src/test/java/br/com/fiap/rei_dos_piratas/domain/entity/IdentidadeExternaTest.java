package br.com.fiap.rei_dos_piratas.domain.entity;

import br.com.fiap.rei_dos_piratas.domain.Enum.ProvedorIdentidade;
import br.com.fiap.rei_dos_piratas.domain.exceptions.CredenciaisInvalidasException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.*;

class IdentidadeExternaTest {

    @Test
    void deveNormalizarEmailRecebidoDoProvedor() {
        var identidade = new IdentidadeExterna(ProvedorIdentidade.GOOGLE, "sub-123", "  Luffy@Gmail.COM ", true, "Monkey D. Luffy");

        assertThat(identidade.email()).isEqualTo("luffy@gmail.com");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = "   ")
    void deveRecusarIdentidadeSemSujeito(String sujeito) {
        assertThatThrownBy(() -> new IdentidadeExterna(ProvedorIdentidade.GOOGLE, sujeito, "a@b.com", true, "Nome"))
                .isInstanceOf(CredenciaisInvalidasException.class);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = "   ")
    void deveRecusarIdentidadeSemEmail(String email) {
        assertThatThrownBy(() -> new IdentidadeExterna(ProvedorIdentidade.GOOGLE, "sub", email, true, "Nome"))
                .isInstanceOf(CredenciaisInvalidasException.class);
    }

    @Test
    void deveRecusarIdentidadeSemProvedor() {
        assertThatThrownBy(() -> new IdentidadeExterna(null, "sub", "a@b.com", true, "Nome"))
                .isInstanceOf(CredenciaisInvalidasException.class);
    }

    @Test
    void deveRecusarEmailNaoVerificadoPeloProvedor() {
        var identidade = new IdentidadeExterna(ProvedorIdentidade.GOOGLE, "sub", "a@b.com", false, "Nome");

        assertThatThrownBy(identidade::exigirEmailVerificado).isInstanceOf(CredenciaisInvalidasException.class);
    }

    @Test
    void deveAceitarEmailVerificadoPeloProvedor() {
        var identidade = new IdentidadeExterna(ProvedorIdentidade.GOOGLE, "sub", "a@b.com", true, "Nome");

        assertThatCode(identidade::exigirEmailVerificado).doesNotThrowAnyException();
    }

    @Test
    void toStringNaoExpoeEmailNemSujeito() {
        var identidade = new IdentidadeExterna(ProvedorIdentidade.GOOGLE, "sub-secreto", "luffy@gmail.com", true, "Luffy");

        assertThat(identidade.toString()).doesNotContain("sub-secreto", "luffy@gmail.com", "Luffy");
    }
}
