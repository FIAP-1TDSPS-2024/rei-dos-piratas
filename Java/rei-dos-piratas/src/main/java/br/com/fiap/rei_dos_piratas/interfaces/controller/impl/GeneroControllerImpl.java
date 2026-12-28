package br.com.fiap.rei_dos_piratas.interfaces.controller.impl;

import br.com.fiap.rei_dos_piratas.application.service.GeneroService;
import br.com.fiap.rei_dos_piratas.interfaces.controller.GeneroController;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.GeneroOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.mapper.negocio.ProdutoDtoMapper;

public class GeneroControllerImpl implements GeneroController {

    private final GeneroService service;

    public GeneroControllerImpl(GeneroService service) {
        this.service = service;
    }

    @Override
    public GeneroOutDto cadastrar(String nome) {
        return ProdutoDtoMapper.toDto(service.cadastrar(nome));
    }

    @Override
    public GeneroOutDto renomear(String codigo, String nome) {
        return ProdutoDtoMapper.toDto(service.renomear(codigo, nome));
    }
}
