package br.com.fiap.rei_dos_piratas.domain.entity;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EnderecoPublicoImagensTest {

    private static final String CHAVE = "produtos/3f2b9c1e-8d4a-4b6f-9e2a-1c5d7e9f0a1b/imagem.png";

    @ParameterizedTest
    @ValueSource(strings = {"https://imagens.exemplo.com", "https://imagens.exemplo.com/", " https://imagens.exemplo.com// "})
    void juntaOEnderecoBaseEAChaveComUmaBarraSo(String base) {
        assertThat(new EnderecoPublicoImagens(base).url(CHAVE)).isEqualTo("https://imagens.exemplo.com/" + CHAVE);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = "  ")
    void semEnderecoConfiguradoNaoHaUrl(String base) {
        assertThat(new EnderecoPublicoImagens(base).url(CHAVE)).isNull();
    }

    @Test
    void enderecoSemHttpEhRecusadoAoSubirAAplicacao() {
        assertThatThrownBy(() -> new EnderecoPublicoImagens("imagens.exemplo.com"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("https://");
    }
}
