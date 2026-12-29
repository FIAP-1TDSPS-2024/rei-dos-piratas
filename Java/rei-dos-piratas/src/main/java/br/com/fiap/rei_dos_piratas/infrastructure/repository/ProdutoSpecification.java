package br.com.fiap.rei_dos_piratas.infrastructure.repository;

import jakarta.persistence.Tuple;
import br.com.fiap.rei_dos_piratas.infrastructure.entity.negocio.JpaSerieEntity;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import br.com.fiap.rei_dos_piratas.domain.Enum.DirecaoOrdenacaoEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.OrdenacaoEstoqueEnum;
import br.com.fiap.rei_dos_piratas.domain.entity.FiltroEstoque;
import br.com.fiap.rei_dos_piratas.domain.entity.FiltroProduto;
import br.com.fiap.rei_dos_piratas.domain.entity.TextoBusca;
import br.com.fiap.rei_dos_piratas.infrastructure.entity.negocio.JpaProdutoEntity;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.hibernate.query.criteria.HibernateCriteriaBuilder;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Traduz o {@link FiltroProduto} para a consulta. Tudo entra como parâmetro vinculado. No PostgreSQL o
 * {@code LIKE '%termo%'} usa os índices trigram da V67; no H2 a mesma consulta roda sem eles.
 */
public final class ProdutoSpecification {

    private static final char ESCAPE = '!';
    /** Abaixo disso quase qualquer palavra é "parecida": só vale o texto exato. */
    private static final int LETRAS_PARA_PARECIDO = 4;

    private ProdutoSpecification() {}

    /** Produtos (ativos ou desativados) que atendem a todos os critérios informados. */
    public static Specification<JpaProdutoEntity> com(FiltroProduto filtro, boolean ativos) {
        return (root, query, cb) -> {
            List<Predicate> criterios = semTexto(filtro, ativos, root, query, cb);
            palavras(filtro, root).forEach(palavra -> criterios.add(contem(palavra, cb)));
            if (ordemDosVolumes(filtro) && query.getResultType() != Long.class) {
                // Volume sem número no fim, igual em qualquer banco
                query.orderBy(cb.asc(cb.coalesce(root.get("numeroVolume"), Integer.MAX_VALUE)), cb.asc(root.get("id")));
            }
            return cb.and(criterios.toArray(Predicate[]::new));
        };
    }

    /** Só com estoque zero. */
    public static Specification<JpaProdutoEntity> semEstoque() {
        return (root, query, cb) -> cb.equal(root.get("estoque"), 0);
    }

    /** Ordem da tela de estoque. O nome normalizado é o começo de texto_busca: a ordem ignora acento e maiúscula. */
    public static Sort ordem(FiltroEstoque filtro) {
        if (filtro.ordenarPor() == null) {
            return ordem(filtro.produto());
        }
        Sort.Direction direcao = filtro.direcao() == DirecaoOrdenacaoEnum.DESC ? Sort.Direction.DESC : Sort.Direction.ASC;
        return Sort.by(direcao, filtro.ordenarPor() == OrdenacaoEstoqueEnum.NOME ? "textoBusca" : "estoque", "id");
    }

    /**
     * Só PostgreSQL: cada palavra aparece como foi escrita ou com grafia parecida ({@code <%} do pg_trgm, que usa os
     * índices da V67 e o limite pg_trgm.word_similarity_threshold). Sem ordenação pedida, o mais parecido vem antes.
     */
    public static Specification<JpaProdutoEntity> parecidosCom(FiltroProduto filtro, boolean ativos) {
        return (root, query, cb) -> {
            HibernateCriteriaBuilder hcb = (HibernateCriteriaBuilder) cb;
            List<Predicate> criterios = semTexto(filtro, ativos, root, query, cb);
            Expression<Double> semelhanca = cb.literal(0d);
            for (Palavra palavra : palavras(filtro, root)) {
                if (palavra.texto().length() < LETRAS_PARA_PARECIDO) {
                    criterios.add(contem(palavra, cb));
                    continue;
                }
                criterios.add(cb.or(contem(palavra, cb), cb.isTrue(
                        hcb.sql("(? <% ?)", Boolean.class, hcb.value(palavra.texto()), palavra.coluna()))));
                semelhanca = cb.sum(semelhanca, cb.function("word_similarity", Double.class,
                        hcb.value(palavra.texto()), palavra.coluna()));
            }
            boolean contagem = query.getResultType() == Long.class;
            if (filtro.ordenarPor() == null && !contagem) {
                query.orderBy(cb.desc(semelhanca), cb.asc(root.get("id")));
            }
            return cb.and(criterios.toArray(Predicate[]::new));
        };
    }

    /** Séries (id e nome) com todas as palavras no nome e algum produto ativo. */
    public static CriteriaQuery<Tuple> series(String trecho, CriteriaBuilder cb) {
        CriteriaQuery<Tuple> query = cb.createTupleQuery();
        Root<JpaSerieEntity> root = query.from(JpaSerieEntity.class);
        Expression<String> nome = root.get("nomeBusca");

        Subquery<Long> ativos = query.subquery(Long.class);
        Root<JpaProdutoEntity> produto = ativos.from(JpaProdutoEntity.class);
        ativos.select(produto.get("id")).where(cb.equal(produto.get("serie"), root), cb.isTrue(produto.get("ativo")));

        List<Predicate> criterios = new ArrayList<>(contemTodas(trecho, nome, cb));
        criterios.add(cb.exists(ativos));
        return query.select(cb.tuple(root.get("id"), root.get("nome")))
                .where(criterios.toArray(Predicate[]::new))
                .orderBy(cb.asc(comecaCom(trecho, nome, cb)), cb.asc(nome), cb.asc(root.get("id")));
    }

    /**
     * Títulos ativos (id e nome) com todas as palavras no nome, sem os volumes das séries que {@link #series} traz para o mesmo texto. O nome normalizado é o começo de texto_busca, então não precisa de
     * coluna própria; o LIKE na coluna inteira é redundante, mas é ele que usa o índice trigram.
     */
    public static CriteriaQuery<Tuple> titulos(String trecho, CriteriaBuilder cb) {
        CriteriaQuery<Tuple> query = cb.createTupleQuery();
        Root<JpaProdutoEntity> root = query.from(JpaProdutoEntity.class);
        Expression<String> texto = root.get("textoBusca");
        Expression<Integer> tamanho = cb.length(root.get("nome"));
        Expression<String> nome = cb.substring(texto, cb.literal(1), tamanho);

        List<Predicate> criterios = new ArrayList<>();
        criterios.add(cb.isTrue(root.get("ativo")));
        criterios.addAll(contemTodas(trecho, texto, cb));
        criterios.addAll(contemTodas(trecho, nome, cb));
        Join<JpaProdutoEntity, JpaSerieEntity> serie = root.join("serie", JoinType.LEFT);
        criterios.add(cb.or(cb.isNull(serie.get("id")),
                cb.not(cb.and(contemTodas(trecho, serie.get("nomeBusca"), cb).toArray(Predicate[]::new)))));
        // O tamanho antes do alfabeto deixa o "Volume 2" antes do "Volume 10"
        return query.select(cb.tuple(root.get("id"), root.get("nome")))
                .where(criterios.toArray(Predicate[]::new))
                .orderBy(cb.asc(comecaCom(trecho, texto, cb)), cb.asc(tamanho), cb.asc(texto), cb.asc(root.get("id")));
    }

    private record Palavra(String texto, Expression<String> coluna) {
    }

    private static List<Palavra> palavras(FiltroProduto filtro, Root<JpaProdutoEntity> root) {
        List<Palavra> palavras = new ArrayList<>();
        TextoBusca.palavras(filtro.busca()).forEach(texto -> palavras.add(new Palavra(texto, root.get("textoBusca"))));
        TextoBusca.palavras(filtro.autor()).forEach(texto -> palavras.add(new Palavra(texto, root.get("autorBusca"))));
        return palavras;
    }

    private static List<Predicate> contemTodas(String trecho, Expression<String> coluna, CriteriaBuilder cb) {
        return TextoBusca.palavras(trecho).stream().map(palavra -> contem(new Palavra(palavra, coluna), cb)).toList();
    }

    /** 0 quando a coluna começa pelo texto, para vir antes na ordem. */
    private static Expression<Integer> comecaCom(String trecho, Expression<String> coluna, CriteriaBuilder cb) {
        String inicio = contendo(TextoBusca.normalizar(trecho)).substring(1);
        return cb.<Integer>selectCase().when(cb.like(coluna, inicio, ESCAPE), 0).otherwise(1);
    }

    private static Predicate contem(Palavra palavra, CriteriaBuilder cb) {
        return cb.like(palavra.coluna(), contendo(palavra.texto()), ESCAPE);
    }

    private static List<Predicate> semTexto(FiltroProduto filtro, boolean ativos, Root<JpaProdutoEntity> root,
                                            CriteriaQuery<?> query, CriteriaBuilder cb) {
        List<Predicate> criterios = new ArrayList<>();
        criterios.add(cb.equal(root.get("ativo"), ativos));
        if (!filtro.generos().isEmpty()) {
            // Subconsulta, e não join: o produto com dois dos gêneros pedidos não pode repetir
            Subquery<Long> comGenero = query.subquery(Long.class);
            Root<JpaProdutoEntity> produto = comGenero.from(JpaProdutoEntity.class);
            comGenero.select(produto.get("id")).where(produto.join("generos").get("codigo").in(filtro.generos()));
            criterios.add(root.get("id").in(comGenero));
        }
        if (filtro.serie() != null) {
            criterios.add(cb.equal(root.get("serie").get("id"), filtro.serie()));
        }
        if (filtro.precoMin() != null) {
            criterios.add(cb.greaterThanOrEqualTo(root.get("preco"), filtro.precoMin()));
        }
        if (filtro.precoMax() != null) {
            criterios.add(cb.lessThanOrEqualTo(root.get("preco"), filtro.precoMax()));
        }
        if (filtro.condicao() != null) {
            criterios.add(cb.equal(root.get("condicao"), filtro.condicao()));
        }
        if (filtro.emPromocao()) {
            criterios.add(cb.greaterThan(root.<BigDecimal>get("precoOriginal"), root.<BigDecimal>get("preco")));
        }
        if (filtro.emEstoque()) {
            criterios.add(cb.greaterThan(root.get("estoque"), 0));
        }
        return criterios;
    }

    /** Dentro de uma série, sem ordenação escolhida, valem os volumes (a consulta já sai ordenada). */
    private static boolean ordemDosVolumes(FiltroProduto filtro) {
        return filtro.ordenarPor() == null && filtro.serie() != null;
    }

    /** O id fecha o desempate: sem ele, produtos iguais no critério podem repetir ou sumir entre as páginas. */
    public static Sort ordem(FiltroProduto filtro) {
        if (ordemDosVolumes(filtro)) {
            return Sort.unsorted();
        }
        if (filtro.ordenarPor() == null) {
            return Sort.by("id");
        }
        Sort.Direction direcao = filtro.direcao() == DirecaoOrdenacaoEnum.DESC ? Sort.Direction.DESC : Sort.Direction.ASC;
        String campo = switch (filtro.ordenarPor()) {
            case PRECO -> "preco";
            case AUTOR -> "autorBusca";
            case GENERO -> "categoria";
        };
        return Sort.by(direcao, campo, "id");
    }

    /** Trecho para o LIKE, com os curingas digitados tratados como texto (escape {@code !}). */
    public static String contendo(String palavra) {
        String literal = palavra.replace("!", "!!").replace("%", "!%").replace("_", "!_");
        return "%" + literal + "%";
    }
}
