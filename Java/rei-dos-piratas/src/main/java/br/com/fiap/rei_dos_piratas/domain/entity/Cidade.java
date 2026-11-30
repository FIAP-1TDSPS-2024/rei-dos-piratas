package br.com.fiap.rei_dos_piratas.domain.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@AllArgsConstructor
@NoArgsConstructor
@Data
public class Cidade {

    Long id;

    String nome;

    Estado estado;

    /** Código do município no IBGE (7 dígitos), exigido na NF-e; vem do CEP. Nulo em cidades antigas. */
    String codigoIbge;

    public Cidade(Long id, String nome, Estado estado) {
        this(id, nome, estado, null);
    }
}
