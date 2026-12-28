package br.com.fiap.rei_dos_piratas.infrastructure.mapper.jpa.negocio;

import br.com.fiap.rei_dos_piratas.domain.entity.Serie;
import br.com.fiap.rei_dos_piratas.infrastructure.entity.negocio.JpaSerieEntity;

public class JpaSerieMapper {

    public static Serie toEntity(JpaSerieEntity serie) {
        return serie == null ? null : new Serie(serie.getId(), serie.getNome());
    }

    public static JpaSerieEntity toJpaEntity(Serie serie) {
        return serie == null ? null : new JpaSerieEntity(serie.id(), serie.nome(), serie.nomeBusca());
    }

    private JpaSerieMapper() {}
}
