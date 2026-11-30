package br.com.fiap.rei_dos_piratas.domain.entity.fiscal;

import br.com.fiap.rei_dos_piratas.domain.Enum.StatusNotaFiscalEnum;
import br.com.fiap.rei_dos_piratas.domain.gateway.NotaFiscalAceita;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class NotaFiscalAceiteTest {

    @Test
    void notaSolicitadaSemDocumentoAguardaEmissao() {
        assertThat(NotaFiscal.venda(10L).aguardaEmissao()).isTrue();
    }

    @Test
    void notaComDocumentoNoEmissorNaoAguardaEmissao() {
        NotaFiscal nota = NotaFiscal.venda(10L);
        nota.setIdDocumento("nf_123");

        assertThat(nota.aguardaEmissao()).isFalse();
    }

    @Test
    void aceiteRegistraODocumentoEOStatusDoEmissor() {
        NotaFiscal nota = NotaFiscal.venda(10L);

        nota.registrarAceite(new NotaFiscalAceita("nf_123", StatusNotaFiscalEnum.PROCESSANDO));

        assertThat(nota.getIdDocumento()).isEqualTo("nf_123");
        assertThat(nota.getStatus()).isEqualTo(StatusNotaFiscalEnum.PROCESSANDO);
    }

    @Test
    void aceiteDepoisDoResultadoNaoRebaixaOStatus() {
        // o webhook de autorização pode chegar antes de a resposta do POST ser gravada
        NotaFiscal nota = NotaFiscal.venda(10L);
        nota.setStatus(StatusNotaFiscalEnum.AUTORIZADA);

        nota.registrarAceite(new NotaFiscalAceita("nf_123", StatusNotaFiscalEnum.PROCESSANDO));

        assertThat(nota.getStatus()).isEqualTo(StatusNotaFiscalEnum.AUTORIZADA);
        assertThat(nota.getIdDocumento()).isEqualTo("nf_123");
    }

    @Test
    void aceiteNaoTrocaODocumentoJaRegistrado() {
        NotaFiscal nota = NotaFiscal.venda(10L);
        nota.setIdDocumento("nf_123");

        nota.registrarAceite(new NotaFiscalAceita("nf_999", StatusNotaFiscalEnum.PROCESSANDO));

        assertThat(nota.getIdDocumento()).isEqualTo("nf_123");
    }
}
