package br.com.fiap.rei_dos_piratas.domain.gateway;

/**
 * Porta para o emissor de NF-e (hoje a SysVelox). Só tipos de domínio: o adaptador traduz para o formato
 * do fornecedor. A porta não cria nem altera {@code NotaFiscal}: devolve o resultado, e o serviço o aplica
 * à nota relida do banco (sem rebaixar status).
 */
public interface GatewayNfe {

    /** Envia para emissão (assíncrona). Sem resposta conclusiva: {@code NotaFiscalSemRespostaException}. */
    NotaFiscalAceita emitir(SolicitacaoNotaFiscal solicitacao);

    /** Situação atual no emissor (plano B quando o webhook não chega). */
    SituacaoNotaFiscal consultar(String idDocumento);

    /** Cancelamento síncrono; só nota autorizada. Recusa da SEFAZ: {@code RegraDeNegocioException}. */
    NotaFiscalCancelada cancelar(String idDocumento, String justificativa);

    /** XML autorizado. */
    byte[] baixarXml(String idDocumento);

    /** PDF do DANFE em A4. */
    byte[] baixarDanfe(String idDocumento);
}
