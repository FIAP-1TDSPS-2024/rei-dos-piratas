package br.com.fiap.rei_dos_piratas.infrastructure.mapper.jpa.cupom;

import br.com.fiap.rei_dos_piratas.domain.entity.cupom.CampoRegraCupom;
import br.com.fiap.rei_dos_piratas.domain.entity.cupom.Cupom;
import br.com.fiap.rei_dos_piratas.domain.entity.cupom.GrupoRegraCupom;
import br.com.fiap.rei_dos_piratas.domain.entity.cupom.OperadorRegraCupom;
import br.com.fiap.rei_dos_piratas.domain.entity.cupom.RegraCupom;
import br.com.fiap.rei_dos_piratas.domain.entity.cupom.UsoCupom;
import br.com.fiap.rei_dos_piratas.infrastructure.entity.cupom.JpaCupomEntity;
import br.com.fiap.rei_dos_piratas.infrastructure.entity.cupom.JpaGrupoRegraCupomEntity;
import br.com.fiap.rei_dos_piratas.infrastructure.entity.cupom.JpaRegraCupomEntity;
import br.com.fiap.rei_dos_piratas.infrastructure.entity.cupom.JpaUsoCupomEntity;

/**
 * Cupom JPA -> domínio. Os catálogos são ligados ao domínio pelo código (nome da constante do enum). Acessa
 * coleções LAZY: chame dentro da transação do repositório.
 */
public final class JpaCupomMapper {

    private JpaCupomMapper() {
    }

    public static Cupom toEntity(JpaCupomEntity e) {
        return Cupom.builder()
                .id(e.getId())
                .codigo(e.getCodigo())
                .descricao(e.getDescricao())
                .alvo(e.getAlvo())
                .tipoDesconto(e.getTipoDesconto())
                .valor(e.getValor())
                .valorMaximoDesconto(e.getValorMaximoDesconto())
                .validoDe(e.getValidoDe())
                .validoAte(e.getValidoAte())
                .limiteUsos(e.getLimiteUsos())
                .usos(e.getUsos())
                .limiteUsosPorCliente(e.getLimiteUsosPorCliente())
                .ativo(e.isAtivo())
                .funcionarioId(e.getFuncionarioId())
                .criadoEm(e.getCriadoEm())
                .grupos(e.getGrupos().stream().map(JpaCupomMapper::toGrupo).toList())
                .build();
    }

    private static GrupoRegraCupom toGrupo(JpaGrupoRegraCupomEntity e) {
        return new GrupoRegraCupom(e.getId(), e.getOrdem(), e.getRegras().stream().map(JpaCupomMapper::toRegra)
                .toList());
    }

    private static RegraCupom toRegra(JpaRegraCupomEntity e) {
        return new RegraCupom(e.getId(), CampoRegraCupom.valueOf(e.getCampo().getCodigo()),
                OperadorRegraCupom.valueOf(e.getOperador().getCodigo()), e.getValor());
    }

    public static UsoCupom toUso(JpaUsoCupomEntity e) {
        return new UsoCupom(e.getId(), e.getCupomId(), e.getPedidoId(), e.getClienteId(), e.getValorDesconto(),
                e.getUsadoEm(), e.getLiberadoEm());
    }
}
