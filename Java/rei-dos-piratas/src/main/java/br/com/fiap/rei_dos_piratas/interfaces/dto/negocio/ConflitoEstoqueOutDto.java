package br.com.fiap.rei_dos_piratas.interfaces.dto.negocio;

/** Corpo do 409: o estoque mudou desde que a pessoa viu a tela. */
public record ConflitoEstoqueOutDto(String message, int estoqueAtual) {
}
