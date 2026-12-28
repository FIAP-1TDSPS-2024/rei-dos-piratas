package br.com.fiap.rei_dos_piratas.domain.entity;

import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GeneroTest {

    @ParameterizedTest
    @CsvSource({"Ficção Científica, FICCAO_CIENTIFICA", "'  Slice   of Life ', SLICE_OF_LIFE", "Sci-Fi & Mecha!, SCI_FI_MECHA"})
    void oCodigoVemDoNomeSemAcentoNemSimbolo(String nome, String codigo) {
        assertThat(Genero.novo(nome).codigo()).isEqualTo(codigo);
        assertThat(Genero.novo(nome).id()).isNull();
    }

    @Test
    void oNomePerdeOsEspacosSobrando() {
        assertThat(Genero.novo("  Slice   of Life ").nome()).isEqualTo("Slice of Life");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "  ", "A", "123456789012345678901234567890123456789012345678901"})
    void nomeTemDe2A50Caracteres(String nome) {
        assertThatThrownBy(() -> Genero.novo(nome)).isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("O nome do gênero deve ter entre 2 e 50 caracteres.");
    }

    @Test
    void nomeSoComSimbolosERecusado() {
        assertThatThrownBy(() -> Genero.novo("!!!")).isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("O nome do gênero precisa ter letras ou números.");
    }

    @Test
    void renomearMantemIdECodigo() {
        assertThat(new Genero(3L, "ACAO", "Acao").renomear(" Ação ")).isEqualTo(new Genero(3L, "ACAO", "Ação"));
    }
}
