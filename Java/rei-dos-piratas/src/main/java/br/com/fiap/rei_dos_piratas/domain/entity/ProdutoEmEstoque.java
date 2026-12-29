package br.com.fiap.rei_dos_piratas.domain.entity;

/** @param ultimoAjuste ajuste manual mais recente; nulo se nunca houve */
public record ProdutoEmEstoque(Produto produto, AjusteEstoque ultimoAjuste) {
}
