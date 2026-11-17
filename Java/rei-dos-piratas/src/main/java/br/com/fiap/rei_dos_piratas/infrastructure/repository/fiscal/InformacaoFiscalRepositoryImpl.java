package br.com.fiap.rei_dos_piratas.infrastructure.repository.fiscal;

import br.com.fiap.rei_dos_piratas.domain.entity.Page;
import br.com.fiap.rei_dos_piratas.domain.entity.fiscal.InformacaoFiscal;
import br.com.fiap.rei_dos_piratas.domain.repository.InformacaoFiscalRepository;
import br.com.fiap.rei_dos_piratas.infrastructure.mapper.jpa.PageMapper;
import br.com.fiap.rei_dos_piratas.infrastructure.mapper.jpa.fiscal.JpaInformacaoFiscalMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Transactional(readOnly = true)
public class InformacaoFiscalRepositoryImpl implements InformacaoFiscalRepository {

    private final JpaInformacaoFiscalEntityRepository repository;

    public InformacaoFiscalRepositoryImpl(JpaInformacaoFiscalEntityRepository repository) {
        this.repository = repository;
    }

    @Override
    public Page<InformacaoFiscal> listAll(int pageNumber, int pageSize) {
        return PageMapper.fromFrameworkPage(repository.findAll(PageRequest.of(pageNumber, pageSize, Sort.by("nome")))
                .map(JpaInformacaoFiscalMapper::toEntity));
    }

    @Override
    public List<InformacaoFiscal> listarTodos() {
        return repository.findAll(Sort.by("nome")).stream().map(JpaInformacaoFiscalMapper::toEntity).toList();
    }

    @Override
    public InformacaoFiscal findById(Long id) {
        return JpaInformacaoFiscalMapper.toEntity(repository.findById(id).orElseThrow());
    }

    @Override
    @Transactional
    public InformacaoFiscal save(InformacaoFiscal informacaoFiscal) {
        Long id = repository.saveAndFlush(JpaInformacaoFiscalMapper.toJpaEntity(informacaoFiscal)).getId();
        log.info("[REPO-FISCAL] Perfil fiscal ID={} gravado", id);
        // Relê para trazer nome e descrição dos códigos (o save só conhece os ids)
        return findById(id);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        repository.deleteById(id);
        log.info("[REPO-FISCAL] Perfil fiscal ID={} removido", id);
    }

    @Override
    public long contarProdutos(Long id) {
        return repository.contarProdutos(id);
    }

    @Override
    public boolean existeOutroComNome(String nome, Long idIgnorado) {
        return idIgnorado == null
                ? repository.existsByNomeIgnoreCase(nome)
                : repository.existsByNomeIgnoreCaseAndIdNot(nome, idIgnorado);
    }
}
