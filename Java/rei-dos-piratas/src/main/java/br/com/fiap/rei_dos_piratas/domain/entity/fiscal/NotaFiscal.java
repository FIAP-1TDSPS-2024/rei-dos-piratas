package br.com.fiap.rei_dos_piratas.domain.entity.fiscal;

import br.com.fiap.rei_dos_piratas.domain.Enum.StatusNotaFiscalEnum;
import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import br.com.fiap.rei_dos_piratas.domain.gateway.NotaFiscalAceita;
import br.com.fiap.rei_dos_piratas.domain.gateway.NotaFiscalCancelada;
import br.com.fiap.rei_dos_piratas.domain.gateway.SituacaoNotaFiscal;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * NF-e emitida pela loja. A nota de venda é filha do Pedido; a nota de devolução é filha da Devolucao
 * e aponta para a nota de venda original ({@code notaOriginal}), cuja chave vai no documento referenciado.
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class NotaFiscal {

    /** Justificativa do cancelamento da nota de pedido cancelado antes do envio (a SEFAZ exige 15+ caracteres). */
    public static final String JUSTIFICATIVA_PEDIDO_CANCELADO = "Pedido cancelado antes do envio da mercadoria";

    private static final int MAX_CODIGO_REJEICAO = 30;
    private static final int MAX_MOTIVO_REJEICAO = 500;

    private Long id;

    /** {@code true} na nota de devolução (finalidade 4), que exige a nota original. */
    private boolean devolucao;

    /** Nota de venda devolvida; só na nota de devolução. */
    private NotaFiscal notaOriginal;

    /** Chave enviada no header Idempotency-Key: estável por nota, nunca reaproveitada com outro corpo. */
    @NotBlank(message = "A chave de idempotência da nota fiscal é obrigatória")
    @Size(max = 190, message = "A chave de idempotência da nota fiscal deve ter até 190 caracteres")
    private String chaveIdempotencia;

    /** Id do documento no emissor (ex.: nf_...), preenchido depois do aceite. */
    @Size(max = 64, message = "O id do documento da nota fiscal deve ter até 64 caracteres")
    private String idDocumento;

    @NotNull(message = "O status da nota fiscal é obrigatório")
    private StatusNotaFiscalEnum status;

    private Integer numero;

    private Integer serie;

    @Pattern(regexp = "\\d{44}", message = "A chave de acesso da nota fiscal deve ter 44 dígitos")
    private String chaveAcesso;

    @Size(max = 64, message = "O protocolo da nota fiscal deve ter até 64 caracteres")
    private String protocolo;

    @Size(max = 30, message = "O código de rejeição da nota fiscal deve ter até 30 caracteres")
    private String codigoRejeicao;

    @Size(max = 500, message = "O motivo de rejeição da nota fiscal deve ter até 500 caracteres")
    private String motivoRejeicao;

    /** Chave do XML autorizado no nosso armazenamento (S3), nunca a URL. */
    @Size(max = 255, message = "A chave do XML da nota fiscal deve ter até 255 caracteres")
    private String chaveXml;

    @NotNull(message = "A data de solicitação da nota fiscal é obrigatória")
    @PastOrPresent(message = "A data de solicitação da nota fiscal deve estar no presente ou passado")
    private LocalDateTime dataSolicitacao;

    @PastOrPresent(message = "A data de autorização da nota fiscal deve estar no presente ou passado")
    private LocalDateTime dataAutorizacao;

    @PastOrPresent(message = "A data de cancelamento da nota fiscal deve estar no presente ou passado")
    private LocalDateTime dataCancelamento;

    /** Nota de venda do pedido, gravada antes de chamar o emissor. */
    public static NotaFiscal venda(Long pedidoId) {
        if (pedidoId == null) {
            throw new RegraDeNegocioException("A nota fiscal de venda exige um pedido já gravado.");
        }
        return solicitada(false, null, "nfe-pedido-" + pedidoId);
    }

    /** Nota de devolução: referencia a nota de venda autorizada do pedido. */
    public static NotaFiscal devolucao(NotaFiscal notaOriginal, Long devolucaoId) {
        if (notaOriginal == null) {
            throw new RegraDeNegocioException("A nota fiscal de devolução exige a nota original do pedido.");
        }
        if (notaOriginal.isDevolucao()) {
            throw new RegraDeNegocioException("A nota original de uma devolução precisa ser a nota de venda.");
        }
        if (!notaOriginal.autorizada()) {
            throw new RegraDeNegocioException("A nota original precisa estar autorizada para emitir a devolução.");
        }
        if (devolucaoId == null) {
            throw new RegraDeNegocioException("A nota fiscal de devolução exige uma devolução já gravada.");
        }
        return solicitada(true, notaOriginal, "nfe-devolucao-" + devolucaoId);
    }

    /** Autorizada pela SEFAZ, com chave de acesso (pode ser referenciada numa devolução). */
    public boolean autorizada() {
        return this.status == StatusNotaFiscalEnum.AUTORIZADA && this.chaveAcesso != null;
    }

    /** Ainda não chegou ao emissor: falta enviar (ou a tentativa anterior ficou sem resposta). */
    public boolean aguardaEmissao() {
        return this.status == StatusNotaFiscalEnum.SOLICITADA && this.idDocumento == null;
    }

    /**
     * Registra a resposta do emissor à emissão. Não rebaixa o status: o resultado (webhook ou consulta)
     * pode ter sido gravado antes da resposta do POST. O id do documento, uma vez gravado, não muda.
     */
    public void registrarAceite(NotaFiscalAceita aceite) {
        if (this.idDocumento == null) {
            this.idDocumento = aceite.idDocumento();
        }
        if (this.status == StatusNotaFiscalEnum.SOLICITADA && aceite.status() != null) {
            this.status = aceite.status();
        }
    }

    /**
     * Aplica a situação informada pelo emissor (consulta ou webhook). Não rebaixa: nota autorizada, rejeitada ou
     * cancelada não volta a um estado anterior, e autorizada e rejeitada não trocam entre si. Erro é transitório.
     */
    public void aplicarSituacao(SituacaoNotaFiscal situacao) {
        if (this.idDocumento == null) {
            this.idDocumento = situacao.idDocumento();
        }
        StatusNotaFiscalEnum novo = situacao.status();
        if (novo == null || !avanca(novo)) {
            return;
        }
        this.status = novo;
        switch (novo) {
            case AUTORIZADA, CONTINGENCIA -> {
                this.numero = situacao.numero();
                this.serie = situacao.serie();
                this.chaveAcesso = situacao.chaveAcesso();
                this.protocolo = situacao.protocolo();
                if (novo == StatusNotaFiscalEnum.AUTORIZADA && this.dataAutorizacao == null) {
                    this.dataAutorizacao = LocalDateTime.now();
                }
            }
            case REJEITADA -> {
                this.codigoRejeicao = limitar(situacao.codigoRejeicao(), MAX_CODIGO_REJEICAO);
                this.motivoRejeicao = limitar(situacao.motivoRejeicao(), MAX_MOTIVO_REJEICAO);
            }
            case CANCELADA -> {
                // Cancelamento informado pelo emissor (webhook ou consulta), não só pelo nosso pedido de cancelamento
                if (this.dataCancelamento == null) {
                    this.dataCancelamento = LocalDateTime.now();
                }
            }
            default -> { }
        }
    }

    /** Autorizada (ou cancelada depois) e com o XML ainda fora do nosso armazenamento. */
    public boolean precisaGuardarXml() {
        boolean comXmlNoEmissor = this.status == StatusNotaFiscalEnum.AUTORIZADA || this.status == StatusNotaFiscalEnum.CANCELADA;
        return comXmlNoEmissor && this.chaveAcesso != null && this.chaveXml == null;
    }

    /** Onde o XML autorizado fica no armazenamento: {@code notas-fiscais/<ano>/<chave de acesso>.xml}. */
    public String chaveArquivoXml() {
        return "notas-fiscais/" + this.dataSolicitacao.getYear() + "/" + this.chaveAcesso + ".xml";
    }

    public void registrarXml(String chave) {
        this.chaveXml = chave;
    }

    public void exigirCancelavel() {
        if (!this.autorizada()) {
            throw new RegraDeNegocioException("Só uma nota fiscal autorizada pode ser cancelada.");
        }
    }

    /** Resultado do cancelamento (síncrono); só muda a nota quando o emissor confirma. */
    public void registrarCancelamento(NotaFiscalCancelada cancelamento) {
        if (cancelamento.status() == StatusNotaFiscalEnum.CANCELADA) {
            this.status = StatusNotaFiscalEnum.CANCELADA;
            if (this.dataCancelamento == null) {
                this.dataCancelamento = LocalDateTime.now();
            }
        }
    }

    /** O emissor só gera o DANFE depois da autorização (ou em contingência). */
    public void exigirDanfeDisponivel() {
        boolean disponivel = this.status == StatusNotaFiscalEnum.AUTORIZADA || this.status == StatusNotaFiscalEnum.CONTINGENCIA;
        if (!disponivel || this.idDocumento == null) {
            throw new RegraDeNegocioException("O DANFE fica disponível depois que a nota fiscal é autorizada.");
        }
    }

    private boolean avanca(StatusNotaFiscalEnum novo) {
        int atual = etapa(this.status);
        int proxima = etapa(novo);
        boolean transitorio = this.status == StatusNotaFiscalEnum.PROCESSANDO || this.status == StatusNotaFiscalEnum.ERRO;
        return proxima > atual || (proxima == atual && transitorio);
    }

    /** Ordem das etapas: o status só anda para frente (erro é transitório, na etapa do processamento). */
    private static int etapa(StatusNotaFiscalEnum status) {
        return switch (status) {
            case SOLICITADA -> 0;
            case PROCESSANDO, ERRO -> 1;
            case CONTINGENCIA -> 2;
            case AUTORIZADA, REJEITADA -> 3;
            case CANCELADA -> 4;
        };
    }

    private static String limitar(String valor, int maximo) {
        return valor == null || valor.length() <= maximo ? valor : valor.substring(0, maximo);
    }

    /** Nota de devolução tem nota original; nota de venda não tem. */
    @AssertTrue(message = "A nota de devolução exige a nota original, e a nota de venda não pode ter nota original")
    public boolean isNotaOriginalConsistente() {
        return this.devolucao == (this.notaOriginal != null);
    }

    private static NotaFiscal solicitada(boolean devolucao, NotaFiscal notaOriginal, String chaveIdempotencia) {
        NotaFiscal nota = new NotaFiscal();
        nota.setDevolucao(devolucao);
        nota.setNotaOriginal(notaOriginal);
        nota.setChaveIdempotencia(chaveIdempotencia);
        nota.setStatus(StatusNotaFiscalEnum.SOLICITADA);
        nota.setDataSolicitacao(LocalDateTime.now());
        return nota;
    }
}
