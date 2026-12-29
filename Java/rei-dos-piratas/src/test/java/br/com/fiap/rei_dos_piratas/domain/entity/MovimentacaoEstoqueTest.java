package br.com.fiap.rei_dos_piratas.domain.entity;

import br.com.fiap.rei_dos_piratas.domain.Enum.OrigemMovimentacaoEstoqueEnum;
import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MovimentacaoEstoqueTest {
    private static final Instant AGORA = Instant.parse("2026-12-29T17:32:00Z");

    @Test
    void estoqueAnteriorSaiDoResultanteEDaQuantidade() {
        assertThat(MovimentacaoEstoque.ajusteManual(1L, 3, 13, 7L, AGORA).estoqueAnterior()).isEqualTo(10);
        assertThat(MovimentacaoEstoque.venda(1L, 2, 0, 5L, AGORA).estoqueAnterior()).isEqualTo(2);
    }

    @Test
    void vendaBaixaECancelamentoEDevolucaoSomam() {
        assertThat(MovimentacaoEstoque.venda(1L, 2, 8, 5L, AGORA).quantidade()).isEqualTo(-2);
        assertThat(MovimentacaoEstoque.cancelamento(1L, 2, 10, 5L, AGORA).quantidade()).isEqualTo(2);
        assertThat(MovimentacaoEstoque.devolucao(1L, 1, 11, 9L, 7L, AGORA).quantidade()).isEqualTo(1);
    }

    @Test
    void ajusteZeroERecusado() {
        recusa(() -> MovimentacaoEstoque.ajusteManual(1L, 0, 10, 7L, AGORA));
    }

    @Test
    void estoqueResultanteNegativoERecusadoEZeroEAceito() {
        recusa(() -> MovimentacaoEstoque.ajusteManual(1L, -1, -1, 7L, AGORA));
        assertThat(MovimentacaoEstoque.ajusteManual(1L, -1, 0, 7L, AGORA).estoqueResultante()).isZero();
    }

    @Test
    void produtoOrigemEDataSaoObrigatorios() {
        recusa(() -> MovimentacaoEstoque.ajusteManual(null, 1, 1, 7L, AGORA));
        recusa(() -> MovimentacaoEstoque.ajusteManual(1L, 1, 1, 7L, null));
        recusa(() -> new MovimentacaoEstoque(null, 1L, 1, 1, null, 7L, null, null, AGORA));
    }

    @Test
    void cadaOrigemExigeQuemOuOQueMudouOEstoque() {
        recusa(() -> MovimentacaoEstoque.ajusteManual(1L, 1, 1, null, AGORA));
        recusa(() -> MovimentacaoEstoque.venda(1L, 1, 1, null, AGORA));
        recusa(() -> MovimentacaoEstoque.cancelamento(1L, 1, 1, null, AGORA));
        recusa(() -> MovimentacaoEstoque.devolucao(1L, 1, 1, null, 7L, AGORA));
        recusa(() -> new MovimentacaoEstoque(null, 1L, 1, 1, OrigemMovimentacaoEstoqueEnum.AJUSTE_MANUAL, 7L, 5L, null, AGORA));
    }

    private static void recusa(org.assertj.core.api.ThrowableAssert.ThrowingCallable criacao) {
        assertThatThrownBy(criacao).isInstanceOf(RegraDeNegocioException.class);
    }
}
