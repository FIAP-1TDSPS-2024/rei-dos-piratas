package br.com.fiap.rei_dos_piratas.domain.entity.fiscal;

import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RegraNotaFiscalTest {

    @Test
    void semIndicadoresConfiguradosValeOPadraoDoEmissor() {
        RegraNotaFiscal regra = new RegraNotaFiscal(null, null);

        assertThat(regra.modalidadeFrete()).isNull();
        assertThat(regra.indicadorPresenca()).isNull();
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 2, 3, 4, 9})
    void aceitaAsModalidadesDeFreteDaNfe(int modalidade) {
        assertThatCode(() -> new RegraNotaFiscal(modalidade, null)).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 5, 8, 10})
    void recusaModalidadeDeFreteInexistente(int modalidade) {
        assertThatThrownBy(() -> new RegraNotaFiscal(modalidade, null))
                .isInstanceOf(RegraDeNegocioException.class);
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 10})
    void recusaIndicadorDePresencaForaDaFaixa(int indicador) {
        assertThatThrownBy(() -> new RegraNotaFiscal(null, indicador))
                .isInstanceOf(RegraDeNegocioException.class);
    }
}
