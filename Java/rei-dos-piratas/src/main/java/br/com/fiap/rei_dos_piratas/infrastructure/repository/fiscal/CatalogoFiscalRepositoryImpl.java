package br.com.fiap.rei_dos_piratas.infrastructure.repository.fiscal;

import br.com.fiap.rei_dos_piratas.domain.entity.fiscal.*;
import br.com.fiap.rei_dos_piratas.domain.repository.CatalogoFiscalRepository;
import br.com.fiap.rei_dos_piratas.infrastructure.mapper.jpa.fiscal.JpaInformacaoFiscalMapper;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Transactional(readOnly = true)
public class CatalogoFiscalRepositoryImpl implements CatalogoFiscalRepository {

    private static final Sort POR_ID = Sort.by("id");

    private final JpaNcmEntityRepository ncms;
    private final JpaCestEntityRepository cests;
    private final JpaCfopEntityRepository cfops;
    private final JpaCsosnEntityRepository csosns;
    private final JpaCstPisCofinsEntityRepository csts;
    private final JpaOrigemMercadoriaEntityRepository origens;
    private final JpaUnidadeComercialEntityRepository unidades;

    public CatalogoFiscalRepositoryImpl(JpaNcmEntityRepository ncms, JpaCestEntityRepository cests,
                                        JpaCfopEntityRepository cfops, JpaCsosnEntityRepository csosns,
                                        JpaCstPisCofinsEntityRepository csts, JpaOrigemMercadoriaEntityRepository origens,
                                        JpaUnidadeComercialEntityRepository unidades) {
        this.ncms = ncms;
        this.cests = cests;
        this.cfops = cfops;
        this.csosns = csosns;
        this.csts = csts;
        this.origens = origens;
        this.unidades = unidades;
    }

    @Override public List<Ncm> listarNcms() { return ncms.findAll(POR_ID).stream().map(JpaInformacaoFiscalMapper::ncm).toList(); }
    @Override public List<Cest> listarCests() { return cests.findAll(POR_ID).stream().map(JpaInformacaoFiscalMapper::cest).toList(); }
    @Override public List<Cfop> listarCfops() { return cfops.findAll(POR_ID).stream().map(JpaInformacaoFiscalMapper::cfop).toList(); }
    @Override public List<Csosn> listarCsosns() { return csosns.findAll(POR_ID).stream().map(JpaInformacaoFiscalMapper::csosn).toList(); }
    @Override public List<CstPisCofins> listarCstsPisCofins() { return csts.findAll(POR_ID).stream().map(JpaInformacaoFiscalMapper::cst).toList(); }
    @Override public List<OrigemMercadoria> listarOrigens() { return origens.findAll(POR_ID).stream().map(JpaInformacaoFiscalMapper::origem).toList(); }
    @Override public List<UnidadeComercial> listarUnidades() {
        return unidades.findAll(Sort.by("sigla")).stream().map(JpaInformacaoFiscalMapper::unidade).toList();
    }

    @Override public Optional<Ncm> ncm(Long id) { return id == null ? Optional.empty() : ncms.findById(id).map(JpaInformacaoFiscalMapper::ncm); }
    @Override public Optional<Cest> cest(Long id) { return id == null ? Optional.empty() : cests.findById(id).map(JpaInformacaoFiscalMapper::cest); }
    @Override public Optional<Cfop> cfop(Long id) { return id == null ? Optional.empty() : cfops.findById(id).map(JpaInformacaoFiscalMapper::cfop); }
    @Override public Optional<Csosn> csosn(Long id) { return id == null ? Optional.empty() : csosns.findById(id).map(JpaInformacaoFiscalMapper::csosn); }
    @Override public Optional<CstPisCofins> cstPisCofins(Long id) { return id == null ? Optional.empty() : csts.findById(id).map(JpaInformacaoFiscalMapper::cst); }
    @Override public Optional<OrigemMercadoria> origem(Long id) { return id == null ? Optional.empty() : origens.findById(id).map(JpaInformacaoFiscalMapper::origem); }
    @Override public Optional<UnidadeComercial> unidade(Long id) { return id == null ? Optional.empty() : unidades.findById(id).map(JpaInformacaoFiscalMapper::unidade); }
}
