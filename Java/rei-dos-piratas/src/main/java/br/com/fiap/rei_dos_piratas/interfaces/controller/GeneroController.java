package br.com.fiap.rei_dos_piratas.interfaces.controller;

import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.GeneroOutDto;

public interface GeneroController {
    GeneroOutDto cadastrar(String nome);
    GeneroOutDto renomear(String codigo, String nome);
}
