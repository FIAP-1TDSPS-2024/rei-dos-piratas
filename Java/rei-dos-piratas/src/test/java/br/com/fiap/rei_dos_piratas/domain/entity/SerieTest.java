package br.com.fiap.rei_dos_piratas.domain.entity;

import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SerieTest {

    @Test
    void novaPerdeOsEspacosSobrando() {
        assertThat(Serie.nova("  One   Piece ")).isEqualTo(new Serie(null, "One Piece"));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "  ", "A"})
    void nomeTemDe2A100Caracteres(String nome) {
        assertThatThrownBy(() -> Serie.nova(nome)).isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("O nome da série deve ter entre 2 e 100 caracteres.");
        assertThatThrownBy(() -> Serie.nova("a".repeat(101))).isInstanceOf(RegraDeNegocioException.class);
        assertThat(Serie.nova("a".repeat(100)).nome()).hasSize(100);
    }

    @Test
    void renomearMantemOId() {
        assertThat(new Serie(3L, "Pokemon").renomear(" Pokémon ")).isEqualTo(new Serie(3L, "Pokémon"));
    }
}
