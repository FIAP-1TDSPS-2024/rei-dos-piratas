package br.com.fiap.rei_dos_piratas.application.service;

import br.com.fiap.rei_dos_piratas.domain.entity.Page;
import br.com.fiap.rei_dos_piratas.domain.entity.cupom.CatalogoRegrasCupom;
import br.com.fiap.rei_dos_piratas.domain.entity.cupom.Cupom;

/** Cadastro dos cupons de desconto pelo painel do funcionário. */
public interface CupomService {
    Page<Cupom> listar(int pageNumber, int pageSize);

    Cupom buscar(Long id);

    /** Cria ativo, sem usos, em nome do funcionário logado. */
    Cupom criar(Cupom cupom);

    /** Cupom já usado só aceita mudar descrição, fim da validade, limites e situação. */
    Cupom atualizar(Long id, Cupom alteracao);

    Cupom desativar(Long id);

    Cupom reativar(Long id);

    CatalogoRegrasCupom catalogo();
}
