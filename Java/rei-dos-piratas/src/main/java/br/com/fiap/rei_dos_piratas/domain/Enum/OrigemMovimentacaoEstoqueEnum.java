package br.com.fiap.rei_dos_piratas.domain.Enum;

/** Por que o estoque mudou. Constante nova exige migration que troque o ck_movimentacoes_estoque_origem. */
public enum OrigemMovimentacaoEstoqueEnum {
    AJUSTE_MANUAL,
    VENDA,
    CANCELAMENTO,
    DEVOLUCAO
}
