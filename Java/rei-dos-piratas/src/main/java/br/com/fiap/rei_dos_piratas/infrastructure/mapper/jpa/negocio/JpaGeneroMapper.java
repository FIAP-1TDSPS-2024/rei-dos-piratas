package br.com.fiap.rei_dos_piratas.infrastructure.mapper.jpa.negocio;

import br.com.fiap.rei_dos_piratas.domain.entity.Genero;
import br.com.fiap.rei_dos_piratas.infrastructure.entity.negocio.JpaGeneroEntity;

public class JpaGeneroMapper {

    public static Genero toEntity(JpaGeneroEntity genero) {
        return new Genero(genero.getId(), genero.getCodigo(), genero.getNome());
    }

    public static JpaGeneroEntity toJpaEntity(Genero genero) {
        return new JpaGeneroEntity(genero.id(), genero.codigo(), genero.nome());
    }

    private JpaGeneroMapper() {}
}
