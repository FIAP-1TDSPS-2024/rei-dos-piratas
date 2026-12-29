package br.com.fiap.rei_dos_piratas.interfaces.dto.negocio;

import java.time.OffsetDateTime;

/**
 * @param funcionario  nome de quem ajustou; nulo na resposta do próprio ajuste
 * @param atualizadoEm no fuso da loja; nulo quando o valor informado já era o gravado
 */
public record AjusteEstoqueOutDto(Long produtoId, int estoqueAnterior, int estoque, String funcionario,
                                  OffsetDateTime atualizadoEm) {
}
