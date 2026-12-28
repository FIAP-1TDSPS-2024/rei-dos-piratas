package br.com.fiap.rei_dos_piratas.interfaces.mapper.cupom;

import br.com.fiap.rei_dos_piratas.domain.entity.Genero;
import br.com.fiap.rei_dos_piratas.domain.Enum.AlvoDescontoEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.TipoDescontoEnum;
import br.com.fiap.rei_dos_piratas.domain.entity.cupom.CampoRegraCupom;
import br.com.fiap.rei_dos_piratas.domain.entity.cupom.CatalogoRegrasCupom;
import br.com.fiap.rei_dos_piratas.domain.entity.cupom.Cupom;
import br.com.fiap.rei_dos_piratas.domain.entity.cupom.GrupoRegraCupom;
import br.com.fiap.rei_dos_piratas.domain.entity.cupom.OperadorRegraCupom;
import br.com.fiap.rei_dos_piratas.domain.entity.cupom.RegraCupom;
import br.com.fiap.rei_dos_piratas.domain.entity.cupom.TipoDadoRegraCupom;
import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import br.com.fiap.rei_dos_piratas.interfaces.dto.cupom.CatalogoRegrasCupomOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.cupom.CondicaoDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.cupom.CupomInDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.cupom.CupomOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.cupom.GrupoCondicoesDto;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Function;

/** Converte os DTOs de cupom; os códigos de texto viram enums e as regras de negócio ficam no domínio. */
public final class CupomDtoMapper {

    private CupomDtoMapper() {}

    public static Cupom toDomain(CupomInDto dto) {
        List<GrupoRegraCupom> grupos = new ArrayList<>();
        List<GrupoCondicoesDto> entrada = dto.grupos() == null ? List.of() : dto.grupos();
        for (int i = 0; i < entrada.size(); i++) {
            List<CondicaoDto> condicoes = entrada.get(i) == null || entrada.get(i).condicoes() == null
                    ? List.of() : entrada.get(i).condicoes();
            grupos.add(new GrupoRegraCupom(null, i + 1, condicoes.stream().map(CupomDtoMapper::toRegra).toList()));
        }
        return Cupom.builder()
                .codigo(dto.codigo())
                .descricao(dto.descricao())
                .alvo(enumOuNulo(dto.alvo(), AlvoDescontoEnum::valueOf, "Alvo do desconto inválido"))
                .tipoDesconto(enumOuNulo(dto.tipoDesconto(), TipoDescontoEnum::valueOf, "Tipo de desconto inválido"))
                .valor(dto.valor())
                .valorMaximoDesconto(dto.valorMaximoDesconto())
                .validoDe(dto.validoDe())
                .validoAte(dto.validoAte())
                .limiteUsos(dto.limiteUsos())
                .limiteUsosPorCliente(dto.limiteUsosPorCliente())
                .grupos(grupos)
                .build();
    }

    private static RegraCupom toRegra(CondicaoDto condicao) {
        if (condicao == null) {
            return new RegraCupom(null, null, null, null);
        }
        return new RegraCupom(null,
                enumOuNulo(condicao.campo(), CampoRegraCupom::valueOf, "Campo de condição desconhecido"),
                enumOuNulo(condicao.operador(), OperadorRegraCupom::valueOf, "Operador de condição desconhecido"),
                condicao.valor());
    }

    private static <E> E enumOuNulo(String texto, Function<String, E> valueOf, String erro) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        try {
            return valueOf.apply(texto.trim());
        } catch (IllegalArgumentException e) {
            throw new RegraDeNegocioException(erro + ": " + texto.trim() + ".");
        }
    }

    public static CupomOutDto toOutDto(Cupom cupom) {
        return new CupomOutDto(cupom.getId(), cupom.getCodigo(), cupom.getDescricao(), nome(cupom.getAlvo()),
                nome(cupom.getTipoDesconto()), cupom.getValor(), cupom.getValorMaximoDesconto(), cupom.getValidoDe(),
                cupom.getValidoAte(), cupom.getLimiteUsos(), cupom.getUsos(), cupom.getLimiteUsosPorCliente(),
                cupom.isAtivo(), cupom.getUsos() > 0, cupom.getCriadoEm(),
                cupom.getGrupos().stream().map(grupo -> new CupomOutDto.GrupoCondicoesOutDto(grupo.getOrdem(),
                        grupo.getRegras().stream().map(regra -> new CondicaoDto(regra.getCampo().name(),
                                regra.getOperador().name(), regra.getValor())).toList())).toList());
    }

    private static String nome(Enum<?> valor) {
        return valor == null ? null : valor.name();
    }

    public static CatalogoRegrasCupomOutDto toOutDto(CatalogoRegrasCupom catalogo) {
        return new CatalogoRegrasCupomOutDto(
                catalogo.campos().stream().map(c -> new CatalogoRegrasCupomOutDto.CampoOutDto(c.campo().name(),
                        c.rotulo(), c.campo().entidade().name(), c.campo().tipoDado().name(), opcoes(c.campo(), catalogo)))
                        .toList(),
                catalogo.operadores().stream().map(o -> new CatalogoRegrasCupomOutDto.OperadorOutDto(
                        o.operador().name(), o.rotulo(),
                        Arrays.stream(TipoDadoRegraCupom.values()).filter(o.operador()::aceita).map(Enum::name).toList(),
                        o.operador().aridade().name())).toList());
    }

    private static List<String> opcoes(CampoRegraCupom campo, CatalogoRegrasCupom catalogo) {
        return switch (campo.tipoDado()) {
            case BOOLEANO -> List.of("true", "false");
            case ENUM -> Arrays.stream(campo.tipoEnum().getEnumConstants()).map(Enum::name).toList();
            case GENERO -> catalogo.generos().stream().map(Genero::codigo).toList();
            default -> List.of();
        };
    }
}
