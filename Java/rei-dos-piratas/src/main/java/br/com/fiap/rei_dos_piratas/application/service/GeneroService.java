package br.com.fiap.rei_dos_piratas.application.service;

import br.com.fiap.rei_dos_piratas.domain.entity.Genero;

/** Cadastro de gêneros. Não há exclusão: produtos e cupons usam o código. */
public interface GeneroService {
    Genero cadastrar(String nome);
    /** Troca só o nome exibido; o código não muda. */
    Genero renomear(String codigo, String nome);
}
