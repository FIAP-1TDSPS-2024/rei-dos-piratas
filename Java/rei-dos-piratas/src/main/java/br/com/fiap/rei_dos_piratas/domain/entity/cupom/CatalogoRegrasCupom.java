package br.com.fiap.rei_dos_piratas.domain.entity.cupom;

import br.com.fiap.rei_dos_piratas.domain.entity.Genero;
import java.util.List;

/**
 * Campos e operadores disponíveis para montar as condições, com os rótulos exibidos na tela, e os gêneros
 * cadastrados (valores do campo de gênero).
 */
public record CatalogoRegrasCupom(List<Campo> campos, List<Operador> operadores, List<Genero> generos) {

    public CatalogoRegrasCupom {
        campos = List.copyOf(campos);
        operadores = List.copyOf(operadores);
        generos = List.copyOf(generos);
    }

    public record Campo(CampoRegraCupom campo, String rotulo) {
    }

    public record Operador(OperadorRegraCupom operador, String rotulo) {
    }
}
