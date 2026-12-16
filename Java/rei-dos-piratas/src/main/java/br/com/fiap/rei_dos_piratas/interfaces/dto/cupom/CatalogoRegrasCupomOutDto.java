package br.com.fiap.rei_dos_piratas.interfaces.dto.cupom;

import java.util.List;

/**
 * Campos e operadores para montar as condições. {@code opcoes}: valores aceitos nos campos ENUM e BOOLEANO.
 * {@code tipos}: tipos de dado aceitos pelo operador. {@code aridade}: UM, LISTA ou DOIS (mínimo;máximo).
 */
public record CatalogoRegrasCupomOutDto(List<CampoOutDto> campos, List<OperadorOutDto> operadores) {

    public record CampoOutDto(String codigo, String rotulo, String entidade, String tipoDado, List<String> opcoes) {
    }

    public record OperadorOutDto(String codigo, String rotulo, List<String> tipos, String aridade) {
    }
}
