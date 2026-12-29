package br.com.fiap.rei_dos_piratas.interfaces.dto.negocio;

/**
 * Mudança do estoque: ou a diferença ({@code ajuste}), ou o valor novo com o que a pessoa estava vendo.
 *
 * @param ajuste          unidades a somar (negativo para tirar)
 * @param estoque         valor novo
 * @param estoqueEsperado estoque mostrado a quem digitou; se já mudou, nada é gravado (409)
 */
public record EstoqueInDto(Long produtoId, Integer ajuste, Integer estoque, Integer estoqueEsperado) {
}
