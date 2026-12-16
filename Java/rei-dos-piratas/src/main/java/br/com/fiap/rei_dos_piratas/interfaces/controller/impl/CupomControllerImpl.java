package br.com.fiap.rei_dos_piratas.interfaces.controller.impl;

import br.com.fiap.rei_dos_piratas.application.service.CupomService;
import br.com.fiap.rei_dos_piratas.domain.entity.Page;
import br.com.fiap.rei_dos_piratas.domain.entity.cupom.Cupom;
import br.com.fiap.rei_dos_piratas.interfaces.controller.CupomController;
import br.com.fiap.rei_dos_piratas.interfaces.dto.cupom.CatalogoRegrasCupomOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.cupom.CupomInDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.cupom.CupomOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.mapper.cupom.CupomDtoMapper;

public class CupomControllerImpl implements CupomController {

    private final CupomService service;

    public CupomControllerImpl(CupomService service) {
        this.service = service;
    }

    @Override
    public Page<CupomOutDto> listar(int pageNumber, int pageSize) {
        Page<Cupom> pagina = service.listar(pageNumber, pageSize);
        return new Page<>(pagina.numberOfPages(), pagina.pageNumber(),
                pagina.pageItems().stream().map(CupomDtoMapper::toOutDto).toList());
    }

    @Override
    public CupomOutDto buscar(Long id) {
        return CupomDtoMapper.toOutDto(service.buscar(id));
    }

    @Override
    public CupomOutDto criar(CupomInDto cupom) {
        return CupomDtoMapper.toOutDto(service.criar(CupomDtoMapper.toDomain(cupom)));
    }

    @Override
    public CupomOutDto atualizar(Long id, CupomInDto cupom) {
        return CupomDtoMapper.toOutDto(service.atualizar(id, CupomDtoMapper.toDomain(cupom)));
    }

    @Override
    public CupomOutDto desativar(Long id) {
        return CupomDtoMapper.toOutDto(service.desativar(id));
    }

    @Override
    public CupomOutDto reativar(Long id) {
        return CupomDtoMapper.toOutDto(service.reativar(id));
    }

    @Override
    public CatalogoRegrasCupomOutDto catalogo() {
        return CupomDtoMapper.toOutDto(service.catalogo());
    }
}
