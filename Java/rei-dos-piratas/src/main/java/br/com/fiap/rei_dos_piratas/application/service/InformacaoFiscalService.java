package br.com.fiap.rei_dos_piratas.application.service;

import br.com.fiap.rei_dos_piratas.domain.entity.Page;
import br.com.fiap.rei_dos_piratas.domain.entity.fiscal.CatalogoFiscal;
import br.com.fiap.rei_dos_piratas.domain.entity.fiscal.InformacaoFiscal;

import java.util.List;

/** CRUD dos perfis fiscais reutilizados pelos produtos. */
public interface InformacaoFiscalService {
    Page<InformacaoFiscal> listAll(int pageNumber, int pageSize);
    List<InformacaoFiscal> listarTodos();
    InformacaoFiscal findById(Long id);
    /** O perfil chega com os códigos só pelo id; o serviço usa os códigos cadastrados. */
    InformacaoFiscal create(InformacaoFiscal informacaoFiscal);
    InformacaoFiscal update(InformacaoFiscal informacaoFiscal);
    /** Só perfil sem produtos: em uso é erro de negócio. */
    void delete(Long id);
    CatalogoFiscal catalogo();
}
