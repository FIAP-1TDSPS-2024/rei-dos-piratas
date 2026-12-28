package br.com.fiap.rei_dos_piratas.interfaces.dto.negocio;

import br.com.fiap.rei_dos_piratas.domain.Enum.TipoSugestaoEnum;

/** O {@code id} é da série ou do produto, conforme o {@code tipo}. */
public record SugestaoPesquisaOutDto(TipoSugestaoEnum tipo, Long id, String nome) {
}
