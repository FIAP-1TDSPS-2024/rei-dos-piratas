package br.com.fiap.rei_dos_piratas.interfaces.dto.cupom;

/**
 * Condição: código do campo e do operador (ver {@code GET /cupons/catalogo}) e o valor como texto (lista separada
 * por {@code ;} em EM_LISTA/FORA_DA_LISTA, {@code mínimo;máximo} em ENTRE, datas em ISO, booleanos true/false).
 */
public record CondicaoDto(String campo, String operador, String valor) {
}
