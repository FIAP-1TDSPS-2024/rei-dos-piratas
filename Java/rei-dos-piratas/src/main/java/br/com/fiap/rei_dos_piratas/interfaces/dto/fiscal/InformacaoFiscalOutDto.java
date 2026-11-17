package br.com.fiap.rei_dos_piratas.interfaces.dto.fiscal;

public record InformacaoFiscalOutDto(Long id, String nome, String descricao, CodigoFiscalOutDto ncm,
                                     CodigoFiscalOutDto origem, CodigoFiscalOutDto cfopEstadual,
                                     CodigoFiscalOutDto cfopInterestadual, CodigoFiscalOutDto csosn,
                                     CodigoFiscalOutDto unidade, CodigoFiscalOutDto cstPis, CodigoFiscalOutDto cstCofins,
                                     CodigoFiscalOutDto cest) {
}
