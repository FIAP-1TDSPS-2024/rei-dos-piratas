package br.com.fiap.rei_dos_piratas.domain.entity;

import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProdutoSerieTest {

    private static final Serie NARUTO = new Serie(5L, "Naruto");
    private static final Serie BLEACH = new Serie(6L, "Bleach");
    private static final List<Serie> CADASTRADAS = List.of(BLEACH, NARUTO);

    private static Produto produto(Serie serie, Integer volume) {
        Produto produto = new Produto(1L);
        produto.setSerie(serie);
        produto.setNumeroVolume(volume);
        return produto;
    }

    private static Produto definir(Produto produto, Produto atual) {
        produto.definirSerie(CADASTRADAS, atual);
        return produto;
    }

    @Test
    void produtoSemSerieContinuaValido() {
        assertThat(definir(produto(null, null), null).getSerie()).isNull();
    }

    @Test
    void trocaOIdPelaSerieCadastradaEOVolumeEOpcional() {
        assertThat(definir(produto(Serie.comId(5L), 3), null)).returns(NARUTO, Produto::getSerie).returns(3, Produto::getNumeroVolume);
        assertThat(definir(produto(Serie.comId(5L), null), null).getSerie()).isEqualTo(NARUTO);
    }

    @Test
    void edicaoSemInformarNadaMantemSerieEVolume() {
        assertThat(definir(produto(null, null), produto(NARUTO, 3))).returns(NARUTO, Produto::getSerie).returns(3, Produto::getNumeroVolume);
    }

    @Test
    void edicaoSoComOVolumeCorrigeOVolumeNaSerieAtual() {
        assertThat(definir(produto(null, 4), produto(NARUTO, 3))).returns(NARUTO, Produto::getSerie).returns(4, Produto::getNumeroVolume);
    }

    @Test
    void trocarASerieNaoCarregaOVolumeAntigo() {
        assertThat(definir(produto(Serie.comId(6L), null), produto(NARUTO, 3))).returns(BLEACH, Produto::getSerie).returns(null, Produto::getNumeroVolume);
    }

    @Test
    void idZeroTiraDaSerie() {
        assertThat(definir(produto(Serie.comId(0L), null), produto(NARUTO, 3))).returns(null, Produto::getSerie).returns(null, Produto::getNumeroVolume);
    }

    @Test
    void volumeSemSerieERecusado() {
        for (Serie semSerie : new Serie[]{null, Serie.comId(0L)}) {
            assertThatThrownBy(() -> definir(produto(semSerie, 3), null)).isInstanceOf(RegraDeNegocioException.class)
                    .hasMessage("O número do volume só vale com uma série. Escolha a série ou deixe o volume em branco.");
        }
    }

    @Test
    void serieInexistenteERecusada() {
        assertThatThrownBy(() -> definir(produto(Serie.comId(99L), null), null)).isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("A série informada não existe. Escolha uma série cadastrada.");
    }

    @ParameterizedTest
    @CsvSource({"0, 1", "-1, 1", "10000, 1", "1, 0", "9999, 0", ", 0"})
    void volumeVaiDe1A9999(Integer volume, int violacoes) {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            assertThat(factory.getValidator().validateProperty(produto(NARUTO, volume), "numeroVolume")).hasSize(violacoes);
        }
    }
}
