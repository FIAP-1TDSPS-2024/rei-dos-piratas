package br.com.fiap.rei_dos_piratas.interfaces.dto.fiscal;

/** Código fiscal: {@code codigo} é como vai na nota (com zeros à esquerda; na unidade, a sigla). */
public record CodigoFiscalOutDto(Long id, String codigo, String nome, String descricao) {
}
