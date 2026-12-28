package br.com.fiap.rei_dos_piratas.domain.entity;

import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PaginacaoTest {

    @Test
    void deveManterPaginaETamanhoValidos() {
        Paginacao paginacao = new Paginacao(3, 20);

        assertThat(paginacao.pagina()).isEqualTo(3);
        assertThat(paginacao.tamanho()).isEqualTo(20);
    }

    @Test
    void tamanhoAcimaDoMaximoViraOMaximo() {
        assertThat(new Paginacao(0, 100).tamanho()).isEqualTo(100);
        assertThat(new Paginacao(0, 101).tamanho()).isEqualTo(100);
    }

    @Test
    void deveRecusarPaginaNegativa() {
        assertThatThrownBy(() -> new Paginacao(-1, 10)).isInstanceOf(RegraDeNegocioException.class);
    }

    @Test
    void deveRecusarTamanhoMenorQueUm() {
        assertThatThrownBy(() -> new Paginacao(0, 0)).isInstanceOf(RegraDeNegocioException.class);
    }
}
