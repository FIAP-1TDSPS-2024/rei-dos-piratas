package br.com.fiap.rei_dos_piratas.domain.entity.fiscal;

/** Unidade comercial da nota (UN, KG...). Sem número oficial: id sequencial e sigla única. */
public record UnidadeComercial(Long id, String sigla, String nome, String descricao) {
}
