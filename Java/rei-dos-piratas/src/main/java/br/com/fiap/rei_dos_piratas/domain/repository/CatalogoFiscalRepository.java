package br.com.fiap.rei_dos_piratas.domain.repository;

import br.com.fiap.rei_dos_piratas.domain.entity.fiscal.*;

import java.util.List;
import java.util.Optional;

/** Tabelas de códigos fiscais (somente leitura), para montar e validar os perfis fiscais. */
public interface CatalogoFiscalRepository {
    List<Ncm> listarNcms();
    List<Cest> listarCests();
    List<Cfop> listarCfops();
    List<Csosn> listarCsosns();
    List<CstPisCofins> listarCstsPisCofins();
    List<OrigemMercadoria> listarOrigens();
    List<UnidadeComercial> listarUnidades();

    Optional<Ncm> ncm(Long id);
    Optional<Cest> cest(Long id);
    Optional<Cfop> cfop(Long id);
    Optional<Csosn> csosn(Long id);
    Optional<CstPisCofins> cstPisCofins(Long id);
    Optional<OrigemMercadoria> origem(Long id);
    Optional<UnidadeComercial> unidade(Long id);
}
