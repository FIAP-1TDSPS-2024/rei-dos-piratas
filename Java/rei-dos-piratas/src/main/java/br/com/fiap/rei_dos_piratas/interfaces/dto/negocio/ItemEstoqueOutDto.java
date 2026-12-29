package br.com.fiap.rei_dos_piratas.interfaces.dto.negocio;

import br.com.fiap.rei_dos_piratas.domain.Enum.CondicaoEnum;

import java.math.BigDecimal;

/** Linha da tela de estoque. */
public record ItemEstoqueOutDto(Long id, String nome, String serie, Integer numeroVolume, CondicaoEnum condicao,
                                BigDecimal preco, boolean ativo, String urlImagem, int estoque,
                                AjusteEstoqueOutDto ultimoAjuste) {
}
