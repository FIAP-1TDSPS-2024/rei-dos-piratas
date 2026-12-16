package br.com.fiap.rei_dos_piratas.domain.entity.cupom;

import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import lombok.Getter;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Grupo de condições: todas precisam valer (E). Entre os grupos de um cupom, basta um valer (OU).
 * <p>
 * As condições de pedido e de cliente decidem se o grupo vale; as de produto escolhem os itens elegíveis.
 * Grupo que vale e não tem condição de produto torna todos os itens elegíveis.
 */
@Getter
public class GrupoRegraCupom {
    private final Long id;
    private final int ordem;
    private final List<RegraCupom> regras;

    public GrupoRegraCupom(Long id, int ordem, List<RegraCupom> regras) {
        if (regras == null || regras.isEmpty()) {
            throw new RegraDeNegocioException("Cada grupo precisa de ao menos uma condição.");
        }
        this.id = id;
        this.ordem = ordem;
        this.regras = List.copyOf(regras);
    }

    /** Posições (no contexto) dos itens que o grupo torna elegíveis; vazio se o grupo não vale. */
    public Set<Integer> itensElegiveis(ContextoCupom contexto) {
        boolean grupoVale = regras.stream().filter(regra -> !regra.porItem())
                .allMatch(regra -> regra.avaliar(contexto, null));
        Set<Integer> elegiveis = new LinkedHashSet<>();
        if (!grupoVale) {
            return elegiveis;
        }
        List<RegraCupom> regrasDeItem = regras.stream().filter(RegraCupom::porItem).toList();
        for (int i = 0; i < contexto.itens().size(); i++) {
            var item = contexto.itens().get(i);
            if (regrasDeItem.stream().allMatch(regra -> regra.avaliar(contexto, item))) {
                elegiveis.add(i);
            }
        }
        return elegiveis;
    }
}
