package br.com.fiap.rei_dos_piratas.interfaces.controller;

import br.com.fiap.rei_dos_piratas.domain.entity.Page;
import br.com.fiap.rei_dos_piratas.interfaces.dto.fiscal.CatalogoFiscalOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.fiscal.InformacaoFiscalInDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.fiscal.InformacaoFiscalOutDto;

import java.util.List;

public interface InformacaoFiscalController {
    Page<InformacaoFiscalOutDto> listAll(int pageNumber, int pageSize);
    List<InformacaoFiscalOutDto> listarTodos();
    InformacaoFiscalOutDto findById(Long id);
    InformacaoFiscalOutDto create(InformacaoFiscalInDto informacaoFiscal);
    InformacaoFiscalOutDto update(Long id, InformacaoFiscalInDto informacaoFiscal);
    void delete(Long id);
    CatalogoFiscalOutDto catalogo();
}
