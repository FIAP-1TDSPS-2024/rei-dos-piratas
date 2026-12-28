package br.com.fiap.rei_dos_piratas.interfaces.controller.impl;

import br.com.fiap.rei_dos_piratas.application.service.SerieService;
import br.com.fiap.rei_dos_piratas.interfaces.controller.SerieController;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.SerieOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.mapper.negocio.ProdutoDtoMapper;

import java.util.List;

public class SerieControllerImpl implements SerieController {

    private final SerieService service;

    public SerieControllerImpl(SerieService service) {
        this.service = service;
    }

    @Override
    public List<SerieOutDto> listar() {
        return service.listar().stream().map(ProdutoDtoMapper::toDto).toList();
    }

    @Override
    public SerieOutDto cadastrar(String nome) {
        return ProdutoDtoMapper.toDto(service.cadastrar(nome));
    }

    @Override
    public SerieOutDto renomear(Long id, String nome) {
        return ProdutoDtoMapper.toDto(service.renomear(id, nome));
    }
}
