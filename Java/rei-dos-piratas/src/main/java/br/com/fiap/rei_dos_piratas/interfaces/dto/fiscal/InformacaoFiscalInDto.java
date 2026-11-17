package br.com.fiap.rei_dos_piratas.interfaces.dto.fiscal;

/** Perfil fiscal: os códigos vão pelo id (o número oficial; na unidade, o id do cadastro). */
public record InformacaoFiscalInDto(String nome, String descricao, Long ncmId, Long origemId, Long cfopEstadualId,
                                    Long cfopInterestadualId, Long csosnId, Long unidadeId, Long cstPisId,
                                    Long cstCofinsId, Long cestId) {
}
