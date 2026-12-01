package br.com.fiap.rei_dos_piratas.domain.entity.fiscal;

import br.com.fiap.rei_dos_piratas.domain.Enum.StatusNotaFiscalEnum;
import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import br.com.fiap.rei_dos_piratas.domain.gateway.NotaFiscalCancelada;
import br.com.fiap.rei_dos_piratas.domain.gateway.SituacaoNotaFiscal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.LocalDateTime;

import static br.com.fiap.rei_dos_piratas.domain.Enum.StatusNotaFiscalEnum.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class NotaFiscalSituacaoTest {

    private static final String CHAVE = "35261145920661000173550010000001231000001234";

    private NotaFiscal notaEm(StatusNotaFiscalEnum status) {
        NotaFiscal nota = NotaFiscal.venda(10L);
        nota.setDataSolicitacao(LocalDateTime.of(2026, 11, 30, 10, 0));
        nota.setIdDocumento("nf_123");
        nota.setStatus(status);
        return nota;
    }

    private SituacaoNotaFiscal autorizada() {
        return new SituacaoNotaFiscal("nf_123", AUTORIZADA, 123, 1, CHAVE, "135260000000001", null, null);
    }

    private SituacaoNotaFiscal situacao(StatusNotaFiscalEnum status) {
        return new SituacaoNotaFiscal("nf_123", status, null, null, null, null, null, null);
    }

    @Test
    void autorizacaoGravaNumeroSerieChaveProtocoloEData() {
        NotaFiscal nota = notaEm(PROCESSANDO);

        nota.aplicarSituacao(autorizada());

        assertThat(nota.getStatus()).isEqualTo(AUTORIZADA);
        assertThat(nota.getNumero()).isEqualTo(123);
        assertThat(nota.getSerie()).isEqualTo(1);
        assertThat(nota.getChaveAcesso()).isEqualTo(CHAVE);
        assertThat(nota.getProtocolo()).isEqualTo("135260000000001");
        assertThat(nota.getDataAutorizacao()).isNotNull();
    }

    @Test
    void rejeicaoGravaCodigoEMotivo() {
        NotaFiscal nota = notaEm(PROCESSANDO);

        nota.aplicarSituacao(new SituacaoNotaFiscal("nf_123", REJEITADA, null, null, null, null, "778", "NCM inexistente"));

        assertThat(nota.getStatus()).isEqualTo(REJEITADA);
        assertThat(nota.getCodigoRejeicao()).isEqualTo("778");
        assertThat(nota.getMotivoRejeicao()).isEqualTo("NCM inexistente");
    }

    @Test
    void motivoDeRejeicaoLongoECortadoNoLimiteDoCampo() {
        NotaFiscal nota = notaEm(PROCESSANDO);

        nota.aplicarSituacao(new SituacaoNotaFiscal("nf_123", REJEITADA, null, null, null, null, "999", "x".repeat(800)));

        assertThat(nota.getMotivoRejeicao()).hasSize(500);
    }

    @Test
    void erroTransitorioPodeVirarAutorizacao() {
        NotaFiscal nota = notaEm(ERRO);

        nota.aplicarSituacao(autorizada());

        assertThat(nota.getStatus()).isEqualTo(AUTORIZADA);
    }

    @Test
    void contingenciaGuardaAChaveEDepoisViraAutorizada() {
        NotaFiscal nota = notaEm(PROCESSANDO);

        nota.aplicarSituacao(new SituacaoNotaFiscal("nf_123", CONTINGENCIA, 123, 1, CHAVE, null, null, null));
        assertThat(nota.getStatus()).isEqualTo(CONTINGENCIA);
        assertThat(nota.getChaveAcesso()).isEqualTo(CHAVE);

        nota.aplicarSituacao(autorizada());
        assertThat(nota.getStatus()).isEqualTo(AUTORIZADA);
        assertThat(nota.getProtocolo()).isEqualTo("135260000000001");
    }

    @ParameterizedTest
    @EnumSource(value = StatusNotaFiscalEnum.class, names = {"PROCESSANDO", "ERRO", "CONTINGENCIA", "REJEITADA"})
    void notaAutorizadaNaoERebaixada(StatusNotaFiscalEnum anterior) {
        NotaFiscal nota = notaEm(PROCESSANDO);
        nota.aplicarSituacao(autorizada());

        nota.aplicarSituacao(situacao(anterior));

        assertThat(nota.getStatus()).isEqualTo(AUTORIZADA);
    }

    @Test
    void notaCanceladaNaoVoltaASerAutorizada() {
        NotaFiscal nota = notaEm(CANCELADA);

        nota.aplicarSituacao(autorizada());

        assertThat(nota.getStatus()).isEqualTo(CANCELADA);
    }

    @Test
    void notaRejeitadaNaoViraAutorizada() {
        NotaFiscal nota = notaEm(REJEITADA);

        nota.aplicarSituacao(autorizada());

        assertThat(nota.getStatus()).isEqualTo(REJEITADA);
    }

    @Test
    void situacaoPreencheODocumentoQuandoOAceiteSePerdeu() {
        NotaFiscal nota = NotaFiscal.venda(10L);

        nota.aplicarSituacao(autorizada());

        assertThat(nota.getIdDocumento()).isEqualTo("nf_123");
    }

    @Test
    void notaAutorizadaSemXmlPrecisaGuardarOXml() {
        NotaFiscal nota = notaEm(PROCESSANDO);
        nota.aplicarSituacao(autorizada());

        assertThat(nota.precisaGuardarXml()).isTrue();
        nota.registrarXml(nota.chaveArquivoXml());
        assertThat(nota.precisaGuardarXml()).isFalse();
    }

    @Test
    void notaNaoAutorizadaNaoTemXmlParaGuardar() {
        assertThat(notaEm(PROCESSANDO).precisaGuardarXml()).isFalse();
    }

    @Test
    void chaveDoXmlUsaOAnoDaSolicitacaoEAChaveDeAcesso() {
        NotaFiscal nota = notaEm(PROCESSANDO);
        nota.aplicarSituacao(autorizada());

        assertThat(nota.chaveArquivoXml()).isEqualTo("notas-fiscais/2026/" + CHAVE + ".xml");
    }

    @Test
    void soNotaAutorizadaPodeSerCancelada() {
        assertThatThrownBy(() -> notaEm(PROCESSANDO).exigirCancelavel())
                .isInstanceOf(RegraDeNegocioException.class);

        NotaFiscal autorizadaNota = notaEm(PROCESSANDO);
        autorizadaNota.aplicarSituacao(autorizada());
        assertThatCode(autorizadaNota::exigirCancelavel).doesNotThrowAnyException();
    }

    @Test
    void cancelamentoConfirmadoMarcaANotaComoCancelada() {
        NotaFiscal nota = notaEm(PROCESSANDO);
        nota.aplicarSituacao(autorizada());

        nota.registrarCancelamento(new NotaFiscalCancelada("nf_123", CANCELADA));

        assertThat(nota.getStatus()).isEqualTo(CANCELADA);
        assertThat(nota.getDataCancelamento()).isNotNull();
        assertThat(nota.getChaveAcesso()).isEqualTo(CHAVE);
    }

    @Test
    void danfeSoExisteDepoisDaAutorizacaoOuEmContingencia() {
        assertThatThrownBy(() -> notaEm(PROCESSANDO).exigirDanfeDisponivel())
                .isInstanceOf(RegraDeNegocioException.class);
        assertThatCode(() -> notaEm(CONTINGENCIA).exigirDanfeDisponivel()).doesNotThrowAnyException();
        assertThatCode(() -> notaEm(AUTORIZADA).exigirDanfeDisponivel()).doesNotThrowAnyException();
    }

    @Test
    void cancelamentoInformadoPeloEmissorRegistraADataDoCancelamento() {
        NotaFiscal nota = notaEm(PROCESSANDO);
        nota.aplicarSituacao(autorizada());

        nota.aplicarSituacao(situacao(CANCELADA));

        assertThat(nota.getStatus()).isEqualTo(CANCELADA);
        assertThat(nota.getDataCancelamento()).isNotNull();
        assertThat(nota.getChaveAcesso()).isEqualTo(CHAVE);
    }
}
