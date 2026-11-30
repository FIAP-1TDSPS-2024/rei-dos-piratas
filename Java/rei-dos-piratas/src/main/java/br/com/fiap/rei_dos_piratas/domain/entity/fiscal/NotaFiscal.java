package br.com.fiap.rei_dos_piratas.domain.entity.fiscal;

import br.com.fiap.rei_dos_piratas.domain.Enum.StatusNotaFiscalEnum;
import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import br.com.fiap.rei_dos_piratas.domain.gateway.NotaFiscalAceita;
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
