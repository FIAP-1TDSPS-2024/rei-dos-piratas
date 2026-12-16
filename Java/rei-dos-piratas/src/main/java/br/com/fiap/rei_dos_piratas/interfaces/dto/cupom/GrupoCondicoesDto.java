package br.com.fiap.rei_dos_piratas.interfaces.dto.cupom;

import java.util.List;

/** Grupo de condições de entrada: todas precisam valer. */
public record GrupoCondicoesDto(List<CondicaoDto> condicoes) {
}
