package br.com.fiap.rei_dos_piratas.interfaces.dto.cupom;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** {@code usado}: já teve uso, então desconto e condições não podem mais ser alterados. */
public record CupomOutDto(Long id, String codigo, String descricao, String alvo, String tipoDesconto,
                          BigDecimal valor, BigDecimal valorMaximoDesconto, Instant validoDe, Instant validoAte,
                          Integer limiteUsos, int usos, Integer limiteUsosPorCliente, boolean ativo, boolean usado,
                          Instant criadoEm, List<GrupoCondicoesOutDto> grupos) {

    public record GrupoCondicoesOutDto(int ordem, List<CondicaoDto> condicoes) {
    }
}
