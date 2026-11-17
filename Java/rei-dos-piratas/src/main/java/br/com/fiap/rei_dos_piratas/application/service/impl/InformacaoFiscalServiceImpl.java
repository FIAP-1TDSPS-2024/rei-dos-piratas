package br.com.fiap.rei_dos_piratas.application.service.impl;

import br.com.fiap.rei_dos_piratas.application.service.InformacaoFiscalService;
import br.com.fiap.rei_dos_piratas.domain.entity.Page;
import br.com.fiap.rei_dos_piratas.domain.entity.fiscal.CatalogoFiscal;
import br.com.fiap.rei_dos_piratas.domain.entity.fiscal.InformacaoFiscal;
import br.com.fiap.rei_dos_piratas.domain.exceptions.RegraDeNegocioException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.ResourceNotFoundException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.UniqueKeyDuplicatedException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.ValidacaoException;
import br.com.fiap.rei_dos_piratas.domain.repository.CatalogoFiscalRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.InformacaoFiscalRepository;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import lombok.extern.slf4j.Slf4j;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;

@Slf4j
public class InformacaoFiscalServiceImpl implements InformacaoFiscalService {

    private final InformacaoFiscalRepository repository;
    private final CatalogoFiscalRepository catalogo;
    private final Validator validator;

    public InformacaoFiscalServiceImpl(InformacaoFiscalRepository repository, CatalogoFiscalRepository catalogo,
                                       Validator validator) {
        this.repository = repository;
        this.catalogo = catalogo;
        this.validator = validator;
    }

    @Override
    public Page<InformacaoFiscal> listAll(int pageNumber, int pageSize) {
        return repository.listAll(pageNumber, pageSize);
    }

    @Override
    public List<InformacaoFiscal> listarTodos() {
        return repository.listarTodos();
    }

    @Override
    public InformacaoFiscal findById(Long id) {
        try {
            return repository.findById(id);
        } catch (NoSuchElementException e) {
            throw new ResourceNotFoundException("Não foi possível encontrar o perfil fiscal " + id);
        }
    }

    @Transactional
    @Override
    public InformacaoFiscal create(InformacaoFiscal informacaoFiscal) {
        informacaoFiscal.setId(null);
        InformacaoFiscal salvo = gravar(informacaoFiscal);
        log.info("[FISCAL] Perfil fiscal ID={} criado", salvo.getId());
        return salvo;
    }

    @Transactional
    @Override
    public InformacaoFiscal update(InformacaoFiscal informacaoFiscal) {
        findById(informacaoFiscal.getId());
        InformacaoFiscal salvo = gravar(informacaoFiscal);
        log.info("[FISCAL] Perfil fiscal ID={} atualizado (vale para todos os produtos que o usam)", salvo.getId());
        return salvo;
    }

    @Transactional
    @Override
    public void delete(Long id) {
        findById(id);
        long produtos = repository.contarProdutos(id);
        if (produtos > 0) {
            throw new RegraDeNegocioException("O perfil fiscal está em uso por " + produtos
                    + " produto(s). Troque o perfil desses produtos antes de excluí-lo.");
        }
        repository.delete(id);
        log.info("[FISCAL] Perfil fiscal ID={} excluído", id);
    }

    @Override
    public CatalogoFiscal catalogo() {
        return new CatalogoFiscal(catalogo.listarNcms(), catalogo.listarOrigens(), catalogo.listarCfops(),
                catalogo.listarCsosns(), catalogo.listarCstsPisCofins(), catalogo.listarCests(), catalogo.listarUnidades());
    }

    private InformacaoFiscal gravar(InformacaoFiscal perfil) {
        Map<String, String> erros = new LinkedHashMap<>();
        // O perfil chega só com os ids: troca pelos códigos cadastrados (código inexistente é erro do campo)
        resolver(perfil.getNcm() == null ? null : perfil.getNcm().id(), catalogo::ncm, perfil::setNcm, "ncm", "NCM", erros);
        resolver(perfil.getOrigem() == null ? null : perfil.getOrigem().id(), catalogo::origem, perfil::setOrigem, "origem", "Origem", erros);
        resolver(perfil.getCfopEstadual() == null ? null : perfil.getCfopEstadual().id(), catalogo::cfop, perfil::setCfopEstadual, "cfopEstadual", "CFOP", erros);
        resolver(perfil.getCfopInterestadual() == null ? null : perfil.getCfopInterestadual().id(), catalogo::cfop, perfil::setCfopInterestadual, "cfopInterestadual", "CFOP", erros);
        resolver(perfil.getCsosn() == null ? null : perfil.getCsosn().id(), catalogo::csosn, perfil::setCsosn, "csosn", "CSOSN", erros);
        resolver(perfil.getUnidade() == null ? null : perfil.getUnidade().id(), catalogo::unidade, perfil::setUnidade, "unidade", "Unidade", erros);
        resolver(perfil.getCstPis() == null ? null : perfil.getCstPis().id(), catalogo::cstPisCofins, perfil::setCstPis, "cstPis", "CST de PIS", erros);
        resolver(perfil.getCstCofins() == null ? null : perfil.getCstCofins().id(), catalogo::cstPisCofins, perfil::setCstCofins, "cstCofins", "CST de COFINS", erros);
        resolver(perfil.getCest() == null ? null : perfil.getCest().id(), catalogo::cest, perfil::setCest, "cest", "CEST", erros);

        for (ConstraintViolation<InformacaoFiscal> v : validator.validate(perfil)) {
            erros.putIfAbsent(v.getPropertyPath().toString(), v.getMessage());
        }
        if (!erros.isEmpty()) {
            log.warn("[FISCAL] Perfil fiscal recusado - {} erro(s)", erros.size());
            throw new ValidacaoException(erros);
        }
        if (repository.existeOutroComNome(perfil.getNome().trim(), perfil.getId())) {
            throw new UniqueKeyDuplicatedException("Já existe um perfil fiscal chamado \"" + perfil.getNome().trim() + "\".");
        }
        perfil.setNome(perfil.getNome().trim());
        return repository.save(perfil);
    }

    private <T> void resolver(Long id, Function<Long, Optional<T>> busca, Consumer<T> atribuir, String campo,
                              String rotulo, Map<String, String> erros) {
        if (id == null) {
            atribuir.accept(null);
            return;
        }
        Optional<T> cadastrado = busca.apply(id);
        if (cadastrado.isEmpty()) {
            erros.put(campo, rotulo + " " + id + " não cadastrado");
        }
        atribuir.accept(cadastrado.orElse(null));
    }
}
