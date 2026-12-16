package br.com.fiap.rei_dos_piratas.interfaces.controller;

import br.com.fiap.rei_dos_piratas.domain.entity.Page;
import br.com.fiap.rei_dos_piratas.interfaces.dto.cupom.CatalogoRegrasCupomOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.cupom.CupomInDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.cupom.CupomOutDto;

public interface CupomController {
    Page<CupomOutDto> listar(int pageNumber, int pageSize);

    CupomOutDto buscar(Long id);

    CupomOutDto criar(CupomInDto cupom);

    CupomOutDto atualizar(Long id, CupomInDto cupom);

    CupomOutDto desativar(Long id);

    CupomOutDto reativar(Long id);

    CatalogoRegrasCupomOutDto catalogo();
}
