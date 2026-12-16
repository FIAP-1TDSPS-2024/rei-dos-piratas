package br.com.fiap.rei_dos_piratas.infrastructure.external_interface.feign.sysvelox;

import br.com.fiap.rei_dos_piratas.domain.Enum.StatusNotaFiscalEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.TipoPagamentoEnum;
import br.com.fiap.rei_dos_piratas.domain.exceptions.NotaFiscalSemRespostaException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import br.com.fiap.rei_dos_piratas.domain.gateway.*;
import br.com.fiap.rei_dos_piratas.infrastructure.external_interface.feign.sysvelox.dto.*;
import feign.RetryableException;
import lombok.extern.slf4j.Slf4j;

import java.math.BigDecimal;
import java.util.function.Supplier;

/**
 * Adaptador da porta {@link GatewayNfe} para a SysVelox Fiscal API. Só traduz: os códigos fiscais e os
 * indicadores vêm prontos na solicitação; campo nulo não é enviado (vale o padrão da API).
 * Erros HTTP já chegam traduzidos pelo {@code SysveloxErrorDecoder}; aqui só o timeout.
 */
@Slf4j
public class GatewayNfeSysVelox implements GatewayNfe {

    /** Finalidade da NF-e de devolução na API ([S-03] §13). */
    private static final int FINALIDADE_DEVOLUCAO = 4;

    private final NfeAppClient api;
    private final String companyId;

    public GatewayNfeSysVelox(NfeAppClient api, String companyId) {
        this.api = api;
        this.companyId = companyId;
    }

    @Override
    public NotaFiscalAceita emitir(SolicitacaoNotaFiscal solicitacao) {
        NfeRequestDto corpo = paraRequisicao(solicitacao);
        NfeResponseDto resposta = semTimeout(() -> api.emitirNfe(solicitacao.chaveIdempotencia(), corpo),
                "emissão da nota " + solicitacao.chaveIdempotencia());
        log.info("[NFE] Nota {} aceita pelo emissor: documento={} status={}",
                solicitacao.chaveIdempotencia(), resposta.id(), resposta.status());
        return new NotaFiscalAceita(resposta.id(), status(resposta.status()));
    }

    @Override
    public SituacaoNotaFiscal consultar(String idDocumento) {
        NfeDocumentoResponseDto nota = semTimeout(() -> api.consultarNfe(idDocumento), "consulta da nota " + idDocumento);
        NfeRejeicaoDto rejeicao = nota.rejeicao();
        return new SituacaoNotaFiscal(nota.id(), status(nota.status()), nota.numero(), nota.serie(),
                nota.chaveAcesso(), nota.protocolo(),
                rejeicao == null ? null : rejeicao.codigo(),
                rejeicao == null ? null : rejeicao.motivo());
    }

    @Override
    public NotaFiscalCancelada cancelar(String idDocumento, String justificativa) {
        NfeCancelamentoResponseDto resposta = semTimeout(
                () -> api.cancelarNfe(idDocumento, new NfeCancelamentoRequestDto(justificativa)),
                "cancelamento da nota " + idDocumento);
        return new NotaFiscalCancelada(resposta.id(), status(resposta.status()));
    }

    @Override
    public byte[] baixarXml(String idDocumento) {
        return semTimeout(() -> api.baixarXml(idDocumento), "download do XML da nota " + idDocumento);
    }

    @Override
    public byte[] baixarDanfe(String idDocumento) {
        return semTimeout(() -> api.baixarDanfe(idDocumento, SysveloxTipoDanfeEnum.A4),
                "download do DANFE da nota " + idDocumento);
    }

    private NfeRequestDto paraRequisicao(SolicitacaoNotaFiscal s) {
        boolean devolucao = s.devolucao();
        return new NfeRequestDto(
                companyId,
                s.itens().stream().map(GatewayNfeSysVelox::item).toList(),
                destinatario(s.destinatario()),
                devolucao ? SysVeloxNfePaymentEnum.sem_pagamento : formaPagamento(s.formaPagamento()),
                null,
                centavos(s.valorFrete()),
                null,
                null,
                s.modalidadeFrete(),
                volumes(s.volumes()),
                s.informacoesComplementares(),
                s.indicadorConsumidorFinal(),
                s.indicadorPresenca(),
                devolucao ? s.chaveAcessoReferenciada() : null,
                devolucao ? FINALIDADE_DEVOLUCAO : null,
                null);
    }

    private static NfeRequestItemDto item(ItemNotaFiscal i) {
        return new NfeRequestItemDto(i.descricao(), i.ncm(), i.cfop(), i.unidade(), i.csosn(), i.cstPis(),
                i.cstCofins(), i.origem(), i.cest(), i.quantidade(), centavos(i.precoUnitario()),
                i.desconto().signum() > 0 ? centavos(i.desconto()) : null);
    }

    private static NfeRequestDestinatarioDto destinatario(DestinatarioNotaFiscal d) {
        if (d == null) {
            return null;
        }
        return new NfeRequestDestinatarioDto(d.documento(), d.nome(), new NfeRequestDestinatarioEnderecoDto(
                d.logradouro(), d.numero(), d.complemento(), d.bairro(), d.codigoMunicipio(), d.municipio(),
                d.uf(), d.cep()));
    }

    private static NfeRequestVolumesDto volumes(VolumeNotaFiscal v) {
        return v == null ? null : new NfeRequestVolumesDto(v.quantidade(), v.especie(), v.pesoLiquidoKg(), v.pesoBrutoKg());
    }

    private static SysVeloxNfePaymentEnum formaPagamento(TipoPagamentoEnum tipo) {
        if (tipo == null) {
            return null;
        }
        return switch (tipo) {
            case PIX -> SysVeloxNfePaymentEnum.pix;
            case BOLETO -> SysVeloxNfePaymentEnum.boleto;
            case CREDIT_CARD -> SysVeloxNfePaymentEnum.cartao_credito;
        };
    }

    /** Reais → centavos inteiros. Fração de centavo é erro nosso: não arredonda. */
    private static Long centavos(BigDecimal valor) {
        if (valor == null) {
            return null;
        }
        try {
            return valor.movePointRight(2).longValueExact();
        } catch (ArithmeticException e) {
            throw new RegraDeNegocioException("Valor da nota fiscal com fração de centavo: " + valor.toPlainString());
        }
    }

    private static StatusNotaFiscalEnum status(SysveloxNfeStatusEnum status) {
        if (status == null) {
            return null;
        }
        return switch (status) {
            case PROCESSANDO, PROCESSING -> StatusNotaFiscalEnum.PROCESSANDO;
            case AUTHORIZED -> StatusNotaFiscalEnum.AUTORIZADA;
            case CONTINGENCIA -> StatusNotaFiscalEnum.CONTINGENCIA;
            case REJECTED -> StatusNotaFiscalEnum.REJEITADA;
            case ERROR -> StatusNotaFiscalEnum.ERRO;
            case CANCELLED -> StatusNotaFiscalEnum.CANCELADA;
        };
    }

    /** Timeout ou falha de conexão: não se sabe se a operação aconteceu; repetir com a mesma chave é seguro. */
    private static <T> T semTimeout(Supplier<T> chamada, String operacao) {
        try {
            return chamada.get();
        } catch (RetryableException e) {
            log.warn("[NFE] Emissor sem resposta na {}", operacao);
            throw new NotaFiscalSemRespostaException("O emissor de nota fiscal não respondeu (" + operacao + ").");
        }
    }
}
