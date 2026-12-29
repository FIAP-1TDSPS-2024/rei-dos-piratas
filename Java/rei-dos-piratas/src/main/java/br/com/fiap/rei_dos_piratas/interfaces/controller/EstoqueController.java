package br.com.fiap.rei_dos_piratas.interfaces.controller;

import br.com.fiap.rei_dos_piratas.domain.entity.FiltroEstoque;
import br.com.fiap.rei_dos_piratas.domain.entity.Page;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.AjusteEstoqueOutDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.EstoqueInDto;
import br.com.fiap.rei_dos_piratas.interfaces.dto.negocio.ItemEstoqueOutDto;

public interface EstoqueController {
    Page<ItemEstoqueOutDto> pesquisar(FiltroEstoque filtro, int pageNumber, int pageSize);

    AjusteEstoqueOutDto atualizar(EstoqueInDto mudanca);

    int consultar(Long produtoId);
}
