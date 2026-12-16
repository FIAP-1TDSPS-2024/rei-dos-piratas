package br.com.fiap.rei_dos_piratas.domain.entity.cupom;

import java.util.List;

/** Campos e operadores disponíveis para montar as condições, com os rótulos exibidos na tela. */
public record CatalogoRegrasCupom(List<Campo> campos, List<Operador> operadores) {

    public CatalogoRegrasCupom {
        campos = List.copyOf(campos);
        operadores = List.copyOf(operadores);
    }

    public record Campo(CampoRegraCupom campo, String rotulo) {
    }

    public record Operador(OperadorRegraCupom operador, String rotulo) {
    }
}
