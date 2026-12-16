package br.com.fiap.rei_dos_piratas.domain.repository;

import br.com.fiap.rei_dos_piratas.domain.entity.cupom.CatalogoRegrasCupom;

/** Catálogo de campos e operadores das regras de cupom (somente leitura; só migration altera). */
public interface CatalogoRegraCupomRepository {
    /** Na ordem do cadastro. */
    CatalogoRegrasCupom carregar();
}
