package br.com.fiap.rei_dos_piratas.interfaces.dto.cupom;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Cupom a criar ou editar. {@code alvo} ({@code ITENS}/{@code FRETE}), {@code tipo_desconto}
 * ({@code PERCENTUAL}/{@code VALOR_FIXO}) e as condições vão como texto; as regras ficam no domínio.
 * Os grupos valem na ordem da lista: E dentro do grupo, OU entre grupos.
 */
public record CupomInDto(String codigo, String descricao, String alvo, String tipoDesconto, BigDecimal valor,
                         BigDecimal valorMaximoDesconto, Instant validoDe, Instant validoAte, Integer limiteUsos,
                         Integer limiteUsosPorCliente, List<GrupoCondicoesDto> grupos) {
}
