package br.com.fiap.rei_dos_piratas.domain.Enum;

public enum TipoEmailEnum {
    CONFIRMACAO_EMAIL,
    CONFIRMACAO_PEDIDO,
    ACOMPANHAMENTO_PEDIDO,
    ENTREGA_PEDIDO,
    CANCELAMENTO_PEDIDO,
    DEVOLUCAO,
    CONFIRMACAO_DEVOLUCAO,
    PROMOCAO,
    NOTA_FISCAL,
    RECUPERACAO_SENHA;

    public boolean isPedidoRelated() {
        return switch (this) {
            case CONFIRMACAO_PEDIDO, ACOMPANHAMENTO_PEDIDO, ENTREGA_PEDIDO, CANCELAMENTO_PEDIDO, NOTA_FISCAL -> true;
            default -> false;
        };
    }

    public boolean isDevolucao() {
        return switch (this) {
            case DEVOLUCAO, CONFIRMACAO_DEVOLUCAO -> true;
            default -> false;
        };
    }
}
