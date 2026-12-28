package br.com.fiap.rei_dos_piratas.infrastructure.repository.Impl;

import br.com.fiap.rei_dos_piratas.domain.entity.SugestaoPesquisa;
import br.com.fiap.rei_dos_piratas.domain.entity.FiltroProduto;
import br.com.fiap.rei_dos_piratas.domain.entity.Page;
import br.com.fiap.rei_dos_piratas.domain.entity.Paginacao;
import br.com.fiap.rei_dos_piratas.domain.entity.Produto;
import br.com.fiap.rei_dos_piratas.domain.entity.TextoBusca;
import br.com.fiap.rei_dos_piratas.domain.repository.ProdutoRepository;
import br.com.fiap.rei_dos_piratas.infrastructure.entity.negocio.JpaProdutoEntity;
import br.com.fiap.rei_dos_piratas.infrastructure.mapper.jpa.PageMapper;
import br.com.fiap.rei_dos_piratas.infrastructure.mapper.jpa.negocio.JpaProdutoMapper;
import br.com.fiap.rei_dos_piratas.infrastructure.repository.JpaProdutoEntityRepository;
import br.com.fiap.rei_dos_piratas.infrastructure.repository.ProdutoSpecification;
import jakarta.persistence.EntityManager;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Slf4j
@Transactional(readOnly = true)
public class ProdutoRepositoryImpl implements ProdutoRepository {

    /** Calibrado com títulos reais: "narto" acha "naruto" (0,50) e "drgon", "dragon" (0,44); "batman" não acha "bakuman" (0,36). */
    private static final String SEMELHANCA_MINIMA = "0.4";

    private final JpaProdutoEntityRepository repository;
    private final EntityManager em;
    private final boolean comparaGrafia;

    /** @param comparaGrafia se o banco tem o pg_trgm (PostgreSQL) */
    public ProdutoRepositoryImpl(JpaProdutoEntityRepository repository, EntityManager em, boolean comparaGrafia) {
        this.repository = repository;
        this.em = em;
        this.comparaGrafia = comparaGrafia;
    }

    @Override
    public Page<Produto> pesquisar(FiltroProduto filtro, Paginacao paginacao) {
        log.debug("[REPO-PRODUTO] Pesquisando produtos ativos - página: {}, tamanho: {}",
                paginacao.pagina(), paginacao.tamanho());
        return pagina(ProdutoSpecification.com(filtro, true), ProdutoSpecification.ordem(filtro), paginacao);
    }

    @Override
    public Page<Produto> pesquisarDesativados(FiltroProduto filtro, Paginacao paginacao) {
        return pagina(ProdutoSpecification.com(filtro, false), ProdutoSpecification.ordem(filtro), paginacao);
    }

    @Override
    public Page<Produto> pesquisarParecidos(FiltroProduto filtro, boolean ativos, Paginacao paginacao) {
        if (!comparaGrafia) {
            return new Page<>(0, paginacao.pagina(), List.of(), 0L);
        }
        // Limite do operador <% só nesta transação (terceiro parâmetro = local)
        em.createNativeQuery("SELECT set_config('pg_trgm.word_similarity_threshold', :limite, true)")
                .setParameter("limite", SEMELHANCA_MINIMA).getSingleResult();
        // Sem ordenação pedida, a própria consulta põe o mais parecido antes
        Sort ordem = filtro.ordenarPor() == null ? Sort.unsorted() : ProdutoSpecification.ordem(filtro);
        return pagina(ProdutoSpecification.parecidosCom(filtro, ativos), ordem, paginacao);
    }

    @Override
    public List<String> sugerirAutores(String trecho, int limite) {
        return this.repository.autoresAtivos(ProdutoSpecification.contendo(TextoBusca.normalizar(trecho)), Limit.of(limite));
    }

    @Override
    public List<SugestaoPesquisa> sugerirSeries(String trecho, int limite) {
        return em.createQuery(ProdutoSpecification.series(trecho, em.getCriteriaBuilder()))
                .setMaxResults(limite).getResultStream()
                .map(serie -> SugestaoPesquisa.serie(serie.get(0, Long.class), serie.get(1, String.class))).toList();
    }

    @Override
    public List<SugestaoPesquisa> sugerirTitulos(String trecho, int limite) {
        return em.createQuery(ProdutoSpecification.titulos(trecho, em.getCriteriaBuilder()))
                .setMaxResults(limite).getResultStream()
                .map(produto -> SugestaoPesquisa.produto(produto.get(0, Long.class), produto.get(1, String.class))).toList();
    }

    private Page<Produto> pagina(Specification<JpaProdutoEntity> criterios, Sort ordem, Paginacao paginacao) {
        return PageMapper.fromFrameworkPage(this.repository.findAll(criterios,
                PageRequest.of(paginacao.pagina(), paginacao.tamanho(), ordem))
                .map(JpaProdutoMapper::toEntity));
    }

    @Override
    public Produto findById(Long id) {
        log.debug("[REPO-PRODUTO] findById - ID={}", id);
        return JpaProdutoMapper.toEntity(this.repository.findById(id).orElseThrow());
    }

    @Override
    @Transactional
    public Produto create(Produto produto) {
        log.debug("[REPO-PRODUTO] Persistindo novo produto: nome='{}'", produto.getNome());
        Produto criado = JpaProdutoMapper.toEntity(
                this.repository.save(JpaProdutoMapper.toJpaEntity(produto)));
        log.info("[REPO-PRODUTO] Produto criado com sucesso - ID={}, nome='{}'", criado.getId(), criado.getNome());
        return criado;
    }

    @Override
    @Transactional
    public Produto update(Produto produto) {
        log.debug("[REPO-PRODUTO] Atualizando produto ID={}", produto.getId());
        Optional<JpaProdutoEntity> produtoExistente = this.repository.findById(produto.getId());

        if (produtoExistente.isPresent()) {
            Produto atualizado = JpaProdutoMapper.toEntity(
                    this.repository.save(JpaProdutoMapper.toJpaEntity(produto)));
            log.debug("[REPO-PRODUTO] Produto ID={} atualizado com sucesso", produto.getId());
            return atualizado;
        } else {
            log.warn("[REPO-PRODUTO] Produto ID={} não encontrado para atualização", produto.getId());
            return null;
        }
    }

}
