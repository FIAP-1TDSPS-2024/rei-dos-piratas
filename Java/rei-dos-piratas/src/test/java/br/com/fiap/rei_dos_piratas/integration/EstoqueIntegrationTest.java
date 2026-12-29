package br.com.fiap.rei_dos_piratas.integration;

import br.com.fiap.rei_dos_piratas.application.service.EstoqueService;
import br.com.fiap.rei_dos_piratas.domain.Enum.DirecaoOrdenacaoEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.OrdenacaoEstoqueEnum;
import br.com.fiap.rei_dos_piratas.domain.Enum.TipoConta;
import br.com.fiap.rei_dos_piratas.domain.entity.AjusteEstoque;
import br.com.fiap.rei_dos_piratas.domain.entity.FiltroEstoque;
import br.com.fiap.rei_dos_piratas.domain.entity.FiltroProduto;
import br.com.fiap.rei_dos_piratas.domain.entity.MovimentacaoEstoque;
import br.com.fiap.rei_dos_piratas.domain.exceptions.EstoqueDesatualizadoException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.EstoqueInsuficienteException;
import br.com.fiap.rei_dos_piratas.domain.exceptions.ResourceNotFoundException;
import br.com.fiap.rei_dos_piratas.domain.repository.MovimentacaoEstoqueRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.ProdutoRepository;
import br.com.fiap.rei_dos_piratas.infrastructure.security.CustomUserDetails;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Sem @Transactional: cada mudança precisa confirmar, como em produção. */
@SpringBootTest
class EstoqueIntegrationTest {
    private static final long PRODUTO = 9811L;

    @Autowired EstoqueService estoques;
    @Autowired ProdutoRepository produtos;
    @Autowired MovimentacaoEstoqueRepository movimentacoes;
    @Autowired EntityManager em;
    @Autowired PlatformTransactionManager manager;
    TransactionTemplate tx;

    @BeforeEach
    void preparar() {
        tx = new TransactionTemplate(manager);
        sql("""
            INSERT INTO PRODUTOS (id,nome,descricao,autor,categoria,endereco_imagem,preco,preco_original,
                estoque,altura,largura,profundidade,peso,condicao,funcionario_id,informacao_fiscal_id)
            VALUES (9811,'Produto Do Estoque','Produto para mudar o estoque','Autor Teste',
                'AVENTURA','https://example.com/manga.jpg',29.90,39.90,10,20,14,2,0.30,'NOVO',1,
                (SELECT id FROM INFORMACOES_FISCAIS WHERE nome = 'Padrão Shopee'))
            """);
        logar();
    }

    @AfterEach
    void limpar() {
        sql("DELETE FROM MOVIMENTACOES_ESTOQUE WHERE produto_id = 9811");
        sql("DELETE FROM PRODUTOS WHERE id = 9811");
        SecurityContextHolder.clearContext();
    }

    private void sql(String sql) {
        tx.executeWithoutResult(status -> em.createNativeQuery(sql).executeUpdate());
    }

    private static void logar() {
        var user = new CustomUserDetails(1L, "test", "test", List.of(), TipoConta.FUNCIONARIO, true);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(user, null, List.of()));
    }

    private long linhasNoHistorico() {
        return ((Number) em.createNativeQuery("SELECT COUNT(*) FROM MOVIMENTACOES_ESTOQUE WHERE produto_id = 9811")
                .getSingleResult()).longValue();
    }

    @Test
    void ajusteEValorDigitadoGravamEOUltimoApareceComOAutor() {
        estoques.ajustar(PRODUTO, 3);
        estoques.definir(PRODUTO, 40, 13);

        assertThat(produtos.estoqueAtual(PRODUTO)).isEqualTo(40);
        assertThat(linhasNoHistorico()).isEqualTo(2);
        String autor = (String) em.createNativeQuery("SELECT nome_completo FROM FUNCIONARIOS WHERE id = 1").getSingleResult();
        assertThat(movimentacoes.ultimosAjustes(List.of(PRODUTO, 1L))).singleElement().satisfies(ajuste -> {
            assertThat(ajuste.anterior()).isEqualTo(13);
            assertThat(ajuste.atual()).isEqualTo(40);
            assertThat(ajuste.funcionario()).isEqualTo(autor);
            assertThat(ajuste.data()).isNotNull();
        });
        assertThat(movimentacoes.ultimosAjustes(List.of())).isEmpty();
    }

    @Test
    void recusasNaoMudamNadaNoBanco() {
        assertThatThrownBy(() -> estoques.ajustar(PRODUTO, -11)).isInstanceOf(EstoqueInsuficienteException.class);
        assertThatThrownBy(() -> estoques.definir(PRODUTO, 5, 9)).isInstanceOf(EstoqueDesatualizadoException.class);
        assertThatThrownBy(() -> estoques.ajustar(999_999L, 1)).isInstanceOf(ResourceNotFoundException.class);

        assertThat(produtos.estoqueAtual(PRODUTO)).isEqualTo(10);
        assertThat(linhasNoHistorico()).isZero();
    }

    private List<Long> pesquisar(String busca, boolean semEstoque, boolean desativados, OrdenacaoEstoqueEnum ordem) {
        var produto = new FiltroProduto(busca, null, null, null, null, null, false, false, null, null);
        return estoques.pesquisar(new FiltroEstoque(produto, semEstoque, desativados, ordem, DirecaoOrdenacaoEnum.ASC), 0, 100)
                .pageItems().stream().map(item -> item.produto().getId()).toList();
    }

    @Test
    void telaFiltraSemEstoqueEDesativadosEOrdena() {
        sql("""
            INSERT INTO PRODUTOS (id,nome,descricao,autor,categoria,endereco_imagem,preco,preco_original,estoque,altura,largura,
                profundidade,peso,condicao,funcionario_id,informacao_fiscal_id,texto_busca,autor_busca,ativo)
            SELECT v.id, v.nome, descricao,autor,categoria,endereco_imagem,preco,preco_original,v.estoque,altura,largura,
                profundidade,peso,condicao,funcionario_id,informacao_fiscal_id,v.busca,autor_busca,v.ativo
            FROM PRODUTOS CROSS JOIN (VALUES (9812,'Órbita',0,'orbita zzestoque',true), (9813,'Navio',3,'navio zzestoque',true),
                (9814,'Zebra',1,'zebra zzestoque',true), (9815,'Fora',0,'fora zzestoque',false)) AS v(id,nome,estoque,busca,ativo)
            WHERE PRODUTOS.id = 9811
            """);
        try {
            assertThat(pesquisar("zzestoque", false, false, null)).containsExactly(9812L, 9813L, 9814L);
            // "Órbita" entre "Navio" e "Zebra": a ordem ignora o acento
            assertThat(pesquisar("zzestoque", false, false, OrdenacaoEstoqueEnum.NOME)).containsExactly(9813L, 9812L, 9814L);
            assertThat(pesquisar("zzestoque", false, false, OrdenacaoEstoqueEnum.ESTOQUE)).containsExactly(9812L, 9814L, 9813L);
            assertThat(pesquisar("zzestoque", true, false, null)).containsExactly(9812L);
            assertThat(pesquisar("zzestoque", false, true, null)).containsExactly(9815L);
        } finally {
            sql("DELETE FROM PRODUTOS WHERE id BETWEEN 9812 AND 9815");
        }
    }

    @Test
    void ajustesSimultaneosValemTodos() throws Exception {
        aoMesmoTempo(8, () -> estoques.ajustar(PRODUTO, 1));

        assertThat(produtos.estoqueAtual(PRODUTO)).isEqualTo(18);
        assertThat(linhasNoHistorico()).isEqualTo(8);
    }

    @Test
    void deVariosValoresDigitadosSobreOMesmoEstoqueSoUmGrava() throws Exception {
        assertThat(aoMesmoTempo(4, () -> estoques.definir(PRODUTO, 25, 10))).isEqualTo(1);

        assertThat(produtos.estoqueAtual(PRODUTO)).isEqualTo(25);
        assertThat(linhasNoHistorico()).isEqualTo(1);
    }

    private int aoMesmoTempo(int vezes, Callable<AjusteEstoque> acao) throws Exception {
        CountDownLatch largada = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(vezes)) {
            var resultados = IntStream.range(0, vezes).mapToObj(i -> executor.submit(() -> {
                logar();
                largada.await();
                try {
                    acao.call();
                    return 1;
                } catch (EstoqueDesatualizadoException e) {
                    return 0;
                }
            })).toList();
            largada.countDown();
            int certos = 0;
            for (var resultado : resultados) {
                certos += resultado.get(30, TimeUnit.SECONDS);
            }
            return certos;
        }
    }

    @Test
    void falhaAoGravarOHistoricoDesfazAMudancaDoEstoque() {
        assertThatThrownBy(() -> tx.executeWithoutResult(status -> {
            produtos.ajustarEstoque(PRODUTO, 5);
            // funcionário que não existe: a chave estrangeira recusa
            movimentacoes.registrar(MovimentacaoEstoque.ajusteManual(PRODUTO, 5, 15, 999_999L, Instant.now()));
        })).isInstanceOf(RuntimeException.class);

        assertThat(produtos.estoqueAtual(PRODUTO)).isEqualTo(10);
    }

    @Test
    void mudarEstoqueSemTransacaoERecusado() {
        assertThatThrownBy(() -> produtos.ajustarEstoque(PRODUTO, 1)).isInstanceOf(IllegalTransactionStateException.class);
        assertThatThrownBy(() -> produtos.definirEstoque(PRODUTO, 1, 10)).isInstanceOf(IllegalTransactionStateException.class);
    }

    @Test
    void oBancoRecusaEstoqueNegativo() {
        assertThatThrownBy(() -> sql("UPDATE PRODUTOS SET estoque = -1 WHERE id = 9811"))
                .rootCause().message().containsIgnoringCase("ck_produtos_estoque");
    }
}
