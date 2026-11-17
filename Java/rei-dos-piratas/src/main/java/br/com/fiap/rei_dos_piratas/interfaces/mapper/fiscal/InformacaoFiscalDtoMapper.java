package br.com.fiap.rei_dos_piratas.interfaces.mapper.fiscal;

import br.com.fiap.rei_dos_piratas.domain.entity.fiscal.*;
import br.com.fiap.rei_dos_piratas.interfaces.dto.fiscal.CatalogoFiscalOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.fiscal.CodigoFiscalOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.fiscal.InformacaoFiscalInDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.fiscal.InformacaoFiscalOutDto;

import java.util.List;
import java.util.function.Function;

public final class InformacaoFiscalDtoMapper {

    private InformacaoFiscalDtoMapper() {
    }

    /** Só os ids dos códigos: o serviço troca pelos cadastrados. */
    public static InformacaoFiscal toEntity(Long id, InformacaoFiscalInDto dto) {
        return new InformacaoFiscal(id, dto.nome(), dto.descricao(),
                dto.ncmId() == null ? null : new Ncm(dto.ncmId(), null, null),
                dto.origemId() == null ? null : new OrigemMercadoria(dto.origemId(), null, null),
                dto.cfopEstadualId() == null ? null : new Cfop(dto.cfopEstadualId(), null, null),
                dto.cfopInterestadualId() == null ? null : new Cfop(dto.cfopInterestadualId(), null, null),
                dto.csosnId() == null ? null : new Csosn(dto.csosnId(), null, null),
                dto.unidadeId() == null ? null : new UnidadeComercial(dto.unidadeId(), null, null, null),
                dto.cstPisId() == null ? null : new CstPisCofins(dto.cstPisId(), null, null),
                dto.cstCofinsId() == null ? null : new CstPisCofins(dto.cstCofinsId(), null, null),
                dto.cestId() == null ? null : new Cest(dto.cestId(), null, null));
    }

    public static InformacaoFiscalOutDto toDto(InformacaoFiscal p) {
        return new InformacaoFiscalOutDto(p.getId(), p.getNome(), p.getDescricao(), ncm(p.getNcm()), origem(p.getOrigem()),
                cfop(p.getCfopEstadual()), cfop(p.getCfopInterestadual()), csosn(p.getCsosn()), unidade(p.getUnidade()),
                cst(p.getCstPis()), cst(p.getCstCofins()), cest(p.getCest()));
    }

    public static CatalogoFiscalOutDto toDto(CatalogoFiscal c) {
        return new CatalogoFiscalOutDto(lista(c.ncms(), InformacaoFiscalDtoMapper::ncm), lista(c.origens(), InformacaoFiscalDtoMapper::origem),
                lista(c.cfops(), InformacaoFiscalDtoMapper::cfop), lista(c.csosns(), InformacaoFiscalDtoMapper::csosn),
                lista(c.cstsPisCofins(), InformacaoFiscalDtoMapper::cst), lista(c.cests(), InformacaoFiscalDtoMapper::cest),
                lista(c.unidades(), InformacaoFiscalDtoMapper::unidade));
    }

    private static <T> List<CodigoFiscalOutDto> lista(List<T> itens, Function<T, CodigoFiscalOutDto> converter) {
        return itens == null ? List.of() : itens.stream().map(converter).toList();
    }

    private static CodigoFiscalOutDto ncm(Ncm c) { return c == null ? null : new CodigoFiscalOutDto(c.id(), c.codigo(), c.nome(), c.descricao()); }
    private static CodigoFiscalOutDto cest(Cest c) { return c == null ? null : new CodigoFiscalOutDto(c.id(), c.codigo(), c.nome(), c.descricao()); }
    private static CodigoFiscalOutDto cfop(Cfop c) { return c == null ? null : new CodigoFiscalOutDto(c.id(), c.codigo(), c.nome(), c.descricao()); }
    private static CodigoFiscalOutDto csosn(Csosn c) { return c == null ? null : new CodigoFiscalOutDto(c.id(), c.codigo(), c.nome(), c.descricao()); }
    private static CodigoFiscalOutDto cst(CstPisCofins c) { return c == null ? null : new CodigoFiscalOutDto(c.id(), c.codigo(), c.nome(), c.descricao()); }
    private static CodigoFiscalOutDto origem(OrigemMercadoria c) { return c == null ? null : new CodigoFiscalOutDto(c.id(), c.codigo(), c.nome(), c.descricao()); }
    private static CodigoFiscalOutDto unidade(UnidadeComercial u) { return u == null ? null : new CodigoFiscalOutDto(u.id(), u.sigla(), u.nome(), u.descricao()); }
}
