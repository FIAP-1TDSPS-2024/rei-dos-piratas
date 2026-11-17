package br.com.fiap.rei_dos_piratas.interfaces.dto.fiscal;

import java.util.List;

public record CatalogoFiscalOutDto(List<CodigoFiscalOutDto> ncms, List<CodigoFiscalOutDto> origens,
                                   List<CodigoFiscalOutDto> cfops, List<CodigoFiscalOutDto> csosns,
                                   List<CodigoFiscalOutDto> cstsPisCofins, List<CodigoFiscalOutDto> cests,
                                   List<CodigoFiscalOutDto> unidades) {
}
