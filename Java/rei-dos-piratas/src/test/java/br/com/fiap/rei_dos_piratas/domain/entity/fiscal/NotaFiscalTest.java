package br.com.fiap.rei_dos_piratas.domain.entity.fiscal;

import br.com.fiap.rei_dos_piratas.domain.Enum.StatusNotaFiscalEnum;
import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class NotaFiscalTest {

    private static final String CHAVE_ACESSO = "35260545920661000173550040000008201880873311";

    private NotaFiscal vendaAutorizada() {
        NotaFiscal venda = NotaFiscal.venda(10L);
        venda.setId(1L);
        venda.setStatus(StatusNotaFiscalEnum.AUTORIZADA);
        venda.setChaveAcesso(CHAVE_ACESSO);
        venda.setDataAutorizacao(LocalDateTime.of(2026, 11, 20, 10, 0));
        return venda;
    }

    @Test
    void notaDeVendaNasceSolicitadaSemNotaOriginal() {
        NotaFiscal venda = NotaFiscal.venda(10L);

        assertThat(venda.isDevolucao()).isFalse();
        assertThat(venda.getNotaOriginal()).isNull();
        assertThat(venda.getStatus()).isEqualTo(StatusNotaFiscalEnum.SOLICITADA);
        assertThat(venda.getDataSolicitacao()).isNotNull();
    }

    @Test
    void notaDeVendaUsaAChaveDeIdempotenciaDoPedido() {
        assertThat(NotaFiscal.venda(10L).getChaveIdempotencia()).isEqualTo("nfe-pedido-10");
    }

    @Test
    void notaDeVendaExigePedidoJaGravado() {
        assertThatThrownBy(() -> NotaFiscal.venda(null)).isInstanceOf(RegraDeNegocioException.class);
    }

    @Test
    void notaDeDevolucaoGuardaANotaOriginal() {
        NotaFiscal original = vendaAutorizada();

        NotaFiscal devolucao = NotaFiscal.devolucao(original, 7L);

        assertThat(devolucao.isDevolucao()).isTrue();
        assertThat(devolucao.getNotaOriginal()).isSameAs(original);
        assertThat(devolucao.getStatus()).isEqualTo(StatusNotaFiscalEnum.SOLICITADA);
        assertThat(devolucao.getChaveIdempotencia()).isEqualTo("nfe-devolucao-7");
    }

    @Test
    void devolucaoSemNotaOriginalLancaRegraDeNegocio() {
        assertThatThrownBy(() -> NotaFiscal.devolucao(null, 7L))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("nota original");
    }

    @Test
    void devolucaoNaoPodeReferenciarOutraNotaDeDevolucao() {
        NotaFiscal outraDevolucao = NotaFiscal.devolucao(vendaAutorizada(), 6L);
        outraDevolucao.setStatus(StatusNotaFiscalEnum.AUTORIZADA);
        outraDevolucao.setChaveAcesso(CHAVE_ACESSO);

        assertThatThrownBy(() -> NotaFiscal.devolucao(outraDevolucao, 7L))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("venda");
    }

    @Test
    void devolucaoExigeNotaOriginalAutorizada() {
        NotaFiscal emProcessamento = NotaFiscal.venda(10L);
        emProcessamento.setStatus(StatusNotaFiscalEnum.PROCESSANDO);

        assertThatThrownBy(() -> NotaFiscal.devolucao(emProcessamento, 7L))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("autorizada");
    }

    @Test
    void devolucaoExigeDevolucaoJaGravada() {
        assertThatThrownBy(() -> NotaFiscal.devolucao(vendaAutorizada(), null))
                .isInstanceOf(RegraDeNegocioException.class);
    }
}
