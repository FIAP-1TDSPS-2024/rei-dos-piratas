package br.com.fiap.rei_dos_piratas.domain.entity;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TextoBuscaTest {

    @Test
    void deveTirarAcentosEMaiusculas() {
        assertThat(TextoBusca.normalizar("Edição ESPECIAL de Ação")).isEqualTo("edicao especial de acao");
    }

    @Test
    void deveJuntarEspacosETirarCaracteresDeControle() {
        assertThat(TextoBusca.normalizar("  One\t\tPiece\u0000 10 ")).isEqualTo("one piece 10");
    }

    @Test
    void devePreservarJaponesECaracteresEspeciais() {
        assertThat(TextoBusca.normalizar("ワンピース がんばれ 100%_")).isEqualTo("ワンピース がんばれ 100%_");
    }

    @Test
    void textoNuloViraVazio() {
        assertThat(TextoBusca.normalizar(null)).isEmpty();
    }

    @Test
    void deveSepararAsPalavrasNormalizadas() {
        assertThat(TextoBusca.palavras(" One  PIECE ")).containsExactly("one", "piece");
        assertThat(TextoBusca.palavras("  ")).isEmpty();
    }
}
