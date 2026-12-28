package br.com.fiap.rei_dos_piratas.domain.repository;

import br.com.fiap.rei_dos_piratas.domain.entity.Genero;

import java.util.List;

public interface GeneroRepository {
    /** Todos os gêneros cadastrados, em ordem alfabética do código. */
    List<Genero> listAll();
    /** Cadastra (sem id) ou altera o nome. */
    Genero salvar(Genero genero);
}
