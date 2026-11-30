package br.com.fiap.rei_dos_piratas.domain.entity.fiscal;

import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;

import java.util.Set;

/**
 * Indicadores da NF-e de venda que dependem de decisão do contador, vindos de configuração
 * (NFE_MODALIDADE_FRETE e NFE_INDICADOR_PRESENCA). Nulo: não é enviado e vale o padrão do emissor.
 *
 * @param modalidadeFrete 0 emitente, 1 destinatário, 2 terceiros, 3 próprio emitente, 4 próprio destinatário,
 *                        9 sem transporte
 * @param indicadorPresenca de 0 a 9, conforme o manual da NF-e
 */
public record RegraNotaFiscal(Integer modalidadeFrete, Integer indicadorPresenca) {

    private static final Set<Integer> MODALIDADES_FRETE = Set.of(0, 1, 2, 3, 4, 9);

    public RegraNotaFiscal {
        if (modalidadeFrete != null && !MODALIDADES_FRETE.contains(modalidadeFrete)) {
            throw new RegraDeNegocioException("Modalidade de frete da nota fiscal inválida: " + modalidadeFrete);
        }
        if (indicadorPresenca != null && (indicadorPresenca < 0 || indicadorPresenca > 9)) {
            throw new RegraDeNegocioException("Indicador de presença da nota fiscal inválido: " + indicadorPresenca);
        }
    }
}
