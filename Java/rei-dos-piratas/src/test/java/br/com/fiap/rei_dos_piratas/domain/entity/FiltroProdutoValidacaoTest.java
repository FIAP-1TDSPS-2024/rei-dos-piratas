package br.com.fiap.rei_dos_piratas.domain.entity;

import br.com.fiap.rei_dos_piratas.domain.Enum.DirecaoOrdenacaoEnum;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class FiltroProdutoValidacaoTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    private List<String> erros(String busca, String autor, String min, String max) {
        return validator.validate(new FiltroProduto(busca, autor, null, valor(min), valor(max), null, null))
                .stream().map(ConstraintViolation::getMessage).toList();
    }

    private static BigDecimal valor(String texto) {
        return texto == null ? null : new BigDecimal(texto);
    }

    @Test
    void filtroVazioEValido() {
        assertThat(validator.validate(FiltroProduto.vazio())).isEmpty();
    }

    @Test
    void textoEmBrancoContaComoNaoInformado() {
        FiltroProduto filtro = new FiltroProduto("  ", "", " ", null, null, null, null);

        assertThat(filtro).isEqualTo(FiltroProduto.vazio());
        assertThat(filtro.direcao()).isEqualTo(DirecaoOrdenacaoEnum.ASC);
    }

    @Test
    void generoEAceitoEmMinusculas() {
        assertThat(new FiltroProduto(null, null, " acao ", null, null, null, null).generos()).containsExactly("ACAO");
    }

    @Test
    void buscaTemDe2A100Caracteres() {
        assertThat(erros("a", null, null, null)).containsExactly("A busca deve ter entre 2 e 100 caracteres");
        assertThat(erros("ab", null, null, null)).isEmpty();
        assertThat(erros("a".repeat(100), null, null, null)).isEmpty();
        assertThat(erros("a".repeat(101), null, null, null)).hasSize(1);
    }

    @Test
    void autorTemAte100Caracteres() {
        assertThat(erros(null, "a".repeat(101), null, null)).containsExactly("O autor deve ter até 100 caracteres");
    }

    @Test
    void precoNegativoNaoEAceito() {
        assertThat(erros(null, null, "-0.01", null)).containsExactly("O preço mínimo não pode ser negativo");
        assertThat(erros(null, null, null, "-0.01")).containsExactly("O preço máximo não pode ser negativo");
    }

    @Test
    void precoForaDoTamanhoDoBancoNaoEAceito() {
        assertThat(erros(null, null, "1E+9", null)).hasSize(1);
    }

    @Test
    void precoMinimoNaoPodePassarDoMaximo() {
        assertThat(erros(null, null, "80", "20")).containsExactly("O preço mínimo não pode ser maior que o preço máximo");
        assertThat(erros(null, null, "20", "20.00")).isEmpty();
    }
}
