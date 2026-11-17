package br.com.fiap.rei_dos_piratas.domain.entity.fiscal;

import java.util.List;

/** Todos os códigos fiscais cadastrados, para montar um perfil. */
public record CatalogoFiscal(List<Ncm> ncms, List<OrigemMercadoria> origens, List<Cfop> cfops, List<Csosn> csosns,
                             List<CstPisCofins> cstsPisCofins, List<Cest> cests, List<UnidadeComercial> unidades) {
}
