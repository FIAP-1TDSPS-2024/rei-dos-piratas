package br.com.fiap.rei_dos_piratas.domain.entity.fiscal;

import br.com.fiap.rei_dos_piratas.domain.Enum.StatusNotaFiscalEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.TipoEventoNfeEnum;
import br.com.fiap.rei_dos_piratas.domain.gateway.SituacaoNotaFiscal;

/**
 * Evento de NF-e recebido do emissor (webhook), já traduzido para o domínio. Aplicado à nota pela mesma regra
 * da consulta ({@link NotaFiscal#aplicarSituacao}), que não rebaixa status: evento repetido ou fora de ordem
 * não muda o resultado.
 *
 * @param tipoOriginal nome do evento no emissor (ex.: {@code nfe.authorized}), para log e idempotência
 * @param idDocumento  id da nota no emissor (liga o evento à {@link NotaFiscal})
 */
public record EventoNfe(
        TipoEventoNfeEnum tipo,
        String tipoOriginal,
        String idDocumento,
        Integer numero,
        Integer serie,
        String chaveAcesso,
        String protocolo,
        String codigoRejeicao,
        String motivoRejeicao
) {
    /** A mesma situação que a consulta ao emissor devolveria. */
    public SituacaoNotaFiscal situacao() {
        return new SituacaoNotaFiscal(idDocumento, status(), numero, serie, chaveAcesso, protocolo,
                codigoRejeicao, motivoRejeicao);
    }

    /**
     * O webhook não traz id do evento: a mesma entrega repetida (até 8 tentativas) tem o mesmo documento e evento.
     */
    public String chaveIdempotencia() {
        return idDocumento + ":" + tipoOriginal;
    }

    private StatusNotaFiscalEnum status() {
        return switch (tipo) {
            case AUTORIZADA -> StatusNotaFiscalEnum.AUTORIZADA;
            case REJEITADA -> StatusNotaFiscalEnum.REJEITADA;
            case CANCELADA -> StatusNotaFiscalEnum.CANCELADA;
        };
    }
}
