package br.com.fiap.rei_dos_piratas.integration;

import br.com.fiap.rei_dos_piratas.domain.entity.Produto;
import br.com.fiap.rei_dos_piratas.domain.entity.fiscal.*;
import br.com.fiap.rei_dos_piratas.domain.repository.CatalogoFiscalRepository;
import br.com.fiap.rei_dos_piratas.domain.repository.InformacaoFiscalRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.NoSuchElementException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Tabelas fiscais (V44–V48): carga inicial, perfil da Shopee e vínculo obrigatório do produto. */
@SpringBootTest
@Transactional
class InformacaoFiscalPersistenciaIntegrationTest {

    @Autowired CatalogoFiscalRepository catalogo;
    @Autowired InformacaoFiscalRepository perfis;
    @Autowired EntityManager em;
    @Autowired br.com.fiap.rei_dos_piratas.domain.repository.ProdutoRepository produtos;

    private InformacaoFiscal padraoShopee() {
        return perfis.listarTodos().stream().filter(p -> p.getNome().equals("Padrão Shopee")).findFirst().orElseThrow();
    }

    @Test
    void codigosOficiaisForamCarregados() {
        assertThat(catalogo.listarOrigens()).hasSize(9).extracting(OrigemMercadoria::codigo).contains("0", "8");
        assertThat(catalogo.listarCsosns()).hasSize(10).extracting(Csosn::codigo).contains("102", "300");
        assertThat(catalogo.listarCstsPisCofins()).hasSize(33).extracting(CstPisCofins::codigo).contains("01", "49", "99");
        assertThat(catalogo.listarCfops()).extracting(Cfop::codigo).contains("5102", "6102", "6108", "1202", "2202");
        assertThat(catalogo.listarNcms()).extracting(Ncm::codigo).contains("49030000", "49019900");
        assertThat(catalogo.listarUnidades()).extracting(UnidadeComercial::sigla).contains("UN", "KG");
        assertThat(catalogo.listarCests()).isEmpty();
    }

    @Test
    void codigoEncontradoTrazNomeEDescricao() {
        Csosn csosn = catalogo.csosn(102L).orElseThrow();

        assertThat(csosn.nome()).isEqualTo("Tributada sem permissão de crédito");
        assertThat(csosn.descricao()).isEqualTo("Tributada pelo Simples Nacional sem permissão de crédito");
        assertThat(catalogo.cfop(9999L)).isEmpty();
    }

    @Test
    void perfilDaShopeeTemOsCodigosDoCadastroAtual() {
        InformacaoFiscal shopee = padraoShopee();

        assertThat(shopee.getNcm().codigo()).isEqualTo("49030000");
        assertThat(shopee.getOrigem().codigo()).isEqualTo("0");
        assertThat(shopee.getCfopEstadual().codigo()).isEqualTo("5102");
        assertThat(shopee.getCfopInterestadual().codigo()).isEqualTo("6102");
        assertThat(shopee.getCsosn().codigo()).isEqualTo("102");
        assertThat(shopee.getUnidade().sigla()).isEqualTo("UN");
        assertThat(shopee.getCstPis().codigo()).isEqualTo("49");
        assertThat(shopee.getCstCofins().codigo()).isEqualTo("49");
        assertThat(shopee.getCest()).isNull();
    }

    @Test
    void salvarPerfilNovoEReleLoComOsCodigos() {
        InformacaoFiscal novo = new InformacaoFiscal(null, "Mangá nacional imune", "Livro imune",
                catalogo.ncm(49019900L).orElseThrow(), catalogo.origem(0L).orElseThrow(),
                catalogo.cfop(5102L).orElseThrow(), catalogo.cfop(6108L).orElseThrow(),
                catalogo.csosn(300L).orElseThrow(), catalogo.unidade(padraoShopee().getUnidade().id()).orElseThrow(),
                catalogo.cstPisCofins(49L).orElseThrow(), catalogo.cstPisCofins(49L).orElseThrow(), null);

        InformacaoFiscal salvo = perfis.save(novo);
        em.flush();
        em.clear();

        InformacaoFiscal relido = perfis.findById(salvo.getId());
        assertThat(relido.getNome()).isEqualTo("Mangá nacional imune");
        assertThat(relido.getCsosn().codigo()).isEqualTo("300");
        assertThat(relido.getCfopInterestadual().nome()).contains("não contribuinte");
        assertThat(perfis.contarProdutos(salvo.getId())).isZero();
    }

    @Test
    void perfilInexistenteLancaNoSuchElement() {
        assertThatThrownBy(() -> perfis.findById(999999L)).isInstanceOf(NoSuchElementException.class);
    }

    @Test
    void nomeDePerfilRepetidoEhDetectadoSemDiferenciarMaiusculas() {
        Long shopee = padraoShopee().getId();

        assertThat(perfis.existeOutroComNome("padrão shopee", null)).isTrue();
        assertThat(perfis.existeOutroComNome("Padrão Shopee", shopee)).isFalse();
        assertThat(perfis.existeOutroComNome("Outro Nome", null)).isFalse();
    }

    @Test
    void produtoNoBancoSemPerfilFiscalEhRecusado() {
        assertThatThrownBy(() -> {
            em.createNativeQuery("""
                INSERT INTO PRODUTOS (id,nome,descricao,autor,categoria,endereco_imagem,preco,preco_original,
                    estoque,altura,largura,profundidade,peso,condicao,funcionario_id)
                VALUES (9801,'Produto Sem Perfil Fiscal','Produto sem perfil fiscal','Autor Teste',
                    'AVENTURA','https://example.com/manga.jpg',29.90,39.90,10,20,14,2,0.30,'NOVO',1)
                """).executeUpdate();
            em.flush();
        }).hasMessageContaining("INFORMACAO_FISCAL_ID");
    }

    @Test
    void produtoCarregaSeuPerfilFiscalComOsCodigos() {
        em.createNativeQuery("""
            INSERT INTO PRODUTOS (id,nome,descricao,autor,categoria,endereco_imagem,preco,preco_original,
                estoque,altura,largura,profundidade,peso,condicao,funcionario_id,informacao_fiscal_id)
            VALUES (9802,'Produto Com Perfil Fiscal','Produto com perfil fiscal','Autor Teste',
                'AVENTURA','https://example.com/manga.jpg',29.90,39.90,10,20,14,2,0.30,'NOVO',1,
                (SELECT id FROM INFORMACOES_FISCAIS WHERE nome = 'Padrão Shopee'))
            """).executeUpdate();
        em.flush();
        em.clear();

        Produto produto = produtos.findById(9802L);

        assertThat(produto.getInformacaoFiscal().getNome()).isEqualTo("Padrão Shopee");
        assertThat(produto.getInformacaoFiscal().getCfopInterestadual().codigo()).isEqualTo("6102");
        assertThat(perfis.contarProdutos(produto.getInformacaoFiscal().getId())).isPositive();
    }
}
