package br.com.fiap.rei_dos_piratas.domain.gateway;

import br.com.fiap.rei_dos_piratas.domain.Enum.TipoPagamentoEnum;

import java.math.BigDecimal;
import java.util.List;

/**
 * Nota a emitir, sem formato de fornecedor. Os códigos fiscais e indicadores vêm do nosso sistema
 * (perfil fiscal e decisões do contador); campo nulo não é enviado e o emissor usa o padrão dele.
 *
 * @param chaveAcessoReferenciada só na devolução: chave da nota de venda original
 * @param formaPagamento ignorada na devolução, que vai sempre sem pagamento
 */
public record SolicitacaoNotaFiscal(
        String chaveIdempotencia,
        boolean devolucao,
        String chaveAcessoReferenciada,
        DestinatarioNotaFiscal destinatario,
        List<ItemNotaFiscal> itens,
        BigDecimal valorFrete,
        TipoPagamentoEnum formaPagamento,
        Integer modalidadeFrete,
        Integer indicadorConsumidorFinal,
        Integer indicadorPresenca,
        String informacoesComplementares,
        VolumeNotaFiscal volumes
) {}
