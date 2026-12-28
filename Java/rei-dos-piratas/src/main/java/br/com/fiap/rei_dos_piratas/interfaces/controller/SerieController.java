package br.com.fiap.rei_dos_piratas.interfaces.controller;

import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.SerieOutDto;

import java.util.List;

public interface SerieController {
    List<SerieOutDto> listar();
    SerieOutDto cadastrar(String nome);
    SerieOutDto renomear(Long id, String nome);
}
