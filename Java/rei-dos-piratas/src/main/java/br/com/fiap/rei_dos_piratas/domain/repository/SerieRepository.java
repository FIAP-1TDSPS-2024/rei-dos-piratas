package br.com.fiap.rei_dos_piratas.domain.repository;

import br.com.fiap.rei_dos_piratas.domain.entity.Serie;

import java.util.List;

public interface SerieRepository {
    /** Todas as séries, em ordem alfabética. */
    List<Serie> listAll();
    /** Cadastra (sem id) ou altera o nome. */
    Serie salvar(Serie serie);
}
