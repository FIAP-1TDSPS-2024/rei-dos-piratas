package br.com.fiap.rei_dos_piratas.application.service;

import br.com.fiap.rei_dos_piratas.domain.entity.Serie;

import java.util.List;

/** Cadastro de séries. Não há exclusão: os produtos apontam para a série. */
public interface SerieService {
    List<Serie> listar();
    Serie cadastrar(String nome);
    Serie renomear(Long id, String nome);
}
