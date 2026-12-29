package br.com.fiap.rei_dos_piratas.domain.entity;

import java.time.Instant;

/**
 * Mudança manual do estoque, para mostrar a quem ajustou.
 *
 * @param funcionario nome de quem ajustou; nulo no resultado do próprio ajuste
 * @param data        nula quando o valor informado já era o gravado (nada mudou)
 */
public record AjusteEstoque(Long produtoId, int anterior, int atual, String funcionario, Instant data) {
}
