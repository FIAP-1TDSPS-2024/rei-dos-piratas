package br.com.fiap.rei_dos_piratas.domain.entity;

import br.com.fiap.rei_dos_piratas.domain.Enum.OrigemMovimentacaoEstoqueEnum;

import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;

import java.time.Instant;

/**
 * Uma mudança do estoque de um produto, com o motivo. Nunca é alterada depois de gravada.
 *
 * @param quantidade        positiva na entrada, negativa na saída
 * @param estoqueResultante estoque logo depois da mudança
 */
public record MovimentacaoEstoque(Long id, Long produtoId, int quantidade, int estoqueResultante,
                                  OrigemMovimentacaoEstoqueEnum origem, Long funcionarioId, Long pedidoId,
                                  Long devolucaoId, Instant data) {

    public MovimentacaoEstoque {
        exigir(produtoId != null && origem != null && data != null, "A movimentação de estoque exige produto, origem e data.");
        exigir(quantidade != 0, "A quantidade da mudança de estoque não pode ser zero.");
        exigir(estoqueResultante >= 0, "O estoque não pode ficar negativo.");
        exigir(switch (origem) {
            case AJUSTE_MANUAL -> funcionarioId != null && pedidoId == null && devolucaoId == null;
            case VENDA, CANCELAMENTO -> pedidoId != null && devolucaoId == null;
            case DEVOLUCAO -> devolucaoId != null && pedidoId == null;
        }, "A movimentação de estoque exige o funcionário, o pedido ou a devolução que a causou.");
    }

    private static void exigir(boolean condicao, String mensagem) {
        if (!condicao) {
            throw new RegraDeNegocioException(mensagem);
        }
    }

    public static MovimentacaoEstoque ajusteManual(Long produtoId, int quantidade, int estoqueResultante,
                                                   Long funcionarioId, Instant data) {
        return new MovimentacaoEstoque(null, produtoId, quantidade, estoqueResultante,
                OrigemMovimentacaoEstoqueEnum.AJUSTE_MANUAL, funcionarioId, null, null, data);
    }

    public static MovimentacaoEstoque venda(Long produtoId, int unidades, int estoqueResultante, Long pedidoId, Instant data) {
        return new MovimentacaoEstoque(null, produtoId, -unidades, estoqueResultante,
                OrigemMovimentacaoEstoqueEnum.VENDA, null, pedidoId, null, data);
    }

    public static MovimentacaoEstoque cancelamento(Long produtoId, int unidades, int estoqueResultante, Long pedidoId, Instant data) {
        return new MovimentacaoEstoque(null, produtoId, unidades, estoqueResultante,
                OrigemMovimentacaoEstoqueEnum.CANCELAMENTO, null, pedidoId, null, data);
    }

    /** @param funcionarioId quem conferiu os itens e decidiu devolvê-los à venda */
    public static MovimentacaoEstoque devolucao(Long produtoId, int unidades, int estoqueResultante, Long devolucaoId,
                                                Long funcionarioId, Instant data) {
        return new MovimentacaoEstoque(null, produtoId, unidades, estoqueResultante,
                OrigemMovimentacaoEstoqueEnum.DEVOLUCAO, funcionarioId, null, devolucaoId, data);
    }

    public int estoqueAnterior() {
        return estoqueResultante - quantidade;
    }
}
