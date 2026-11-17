package br.com.fiap.rei_dos_piratas.interfaces.controller.impl;

import br.com.fiap.rei_dos_piratas.application.service.InformacaoFiscalService;
import br.com.fiap.rei_dos_piratas.domain.entity.Page;
import br.com.fiap.rei_dos_piratas.domain.entity.fiscal.InformacaoFiscal;
import br.com.fiap.rei_dos_piratas.interfaces.controller.InformacaoFiscalController;
import br.com.fiap.rei_dos_piratas.interfaces.dto.fiscal.CatalogoFiscalOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.fiscal.InformacaoFiscalInDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.fiscal.InformacaoFiscalOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.mapper.fiscal.InformacaoFiscalDtoMapper;

import java.util.List;

public class InformacaoFiscalControllerImpl implements InformacaoFiscalController {

    private final InformacaoFiscalService service;

    public InformacaoFiscalControllerImpl(InformacaoFiscalService service) {
        this.service = service;
    }

    @Override
    public Page<InformacaoFiscalOutDto> listAll(int pageNumber, int pageSize) {
        Page<InformacaoFiscal> pagina = service.listAll(pageNumber, pageSize);
        return new Page<>(pagina.numberOfPages(), pagina.pageNumber(),
                pagina.pageItems().stream().map(InformacaoFiscalDtoMapper::toDto).toList());
    }

    @Override
    public List<InformacaoFiscalOutDto> listarTodos() {
        return service.listarTodos().stream().map(InformacaoFiscalDtoMapper::toDto).toList();
    }

    @Override
    public InformacaoFiscalOutDto findById(Long id) {
        return InformacaoFiscalDtoMapper.toDto(service.findById(id));
    }

    @Override
    public InformacaoFiscalOutDto create(InformacaoFiscalInDto informacaoFiscal) {
        return InformacaoFiscalDtoMapper.toDto(service.create(InformacaoFiscalDtoMapper.toEntity(null, informacaoFiscal)));
    }

    @Override
    public InformacaoFiscalOutDto update(Long id, InformacaoFiscalInDto informacaoFiscal) {
        return InformacaoFiscalDtoMapper.toDto(service.update(InformacaoFiscalDtoMapper.toEntity(id, informacaoFiscal)));
    }

    @Override
    public void delete(Long id) {
        service.delete(id);
    }

    @Override
    public CatalogoFiscalOutDto catalogo() {
        return InformacaoFiscalDtoMapper.toDto(service.catalogo());
    }
}
