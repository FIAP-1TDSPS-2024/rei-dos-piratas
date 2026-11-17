package br.com.fiap.rei_dos_piratas.domain.entity.fiscal;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class InformacaoFiscalValidacaoTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    /** O perfil que a loja usa hoje na Shopee. */
    private InformacaoFiscal padraoShopee() {
        return new InformacaoFiscal(1L, "Padrão Shopee", "Configuração usada hoje na Shopee",
                new Ncm(49030000L, "Álbuns ou livros de ilustrações para crianças", null),
                new OrigemMercadoria(0L, "Nacional", null),
                new Cfop(5102L, "Venda de mercadoria adquirida de terceiros", null),
                new Cfop(6102L, "Venda de mercadoria adquirida de terceiros", null),
                new Csosn(102L, "Tributada pelo Simples Nacional sem permissão de crédito", null),
                new UnidadeComercial(1L, "UN", "Unidade", null),
                new CstPisCofins(49L, "Outras operações de saída", null),
                new CstPisCofins(49L, "Outras operações de saída", null),
                null);
    }

    private Set<String> camposComErro(InformacaoFiscal perfil) {
        return validator.validate(perfil).stream()
                .map(v -> v.getPropertyPath().toString())
                .collect(java.util.stream.Collectors.toSet());
    }

    @Test
    void perfilDaShopeeEhValido() {
        assertThat(validator.validate(padraoShopee())).isEmpty();
    }

    @Test
    void cestEhOpcional() {
        InformacaoFiscal perfil = padraoShopee();
        perfil.setCest(null);

        assertThat(validator.validate(perfil)).isEmpty();
    }

    @Test
    void nomeEhObrigatorio() {
        InformacaoFiscal perfil = padraoShopee();
        perfil.setNome(" ");

        assertThat(camposComErro(perfil)).contains("nome");
    }

    @Test
    void codigosObrigatoriosFaltandoGeramViolacao() {
        InformacaoFiscal perfil = padraoShopee();
        perfil.setNcm(null);
        perfil.setOrigem(null);
        perfil.setCfopEstadual(null);
        perfil.setCfopInterestadual(null);
        perfil.setCsosn(null);
        perfil.setUnidade(null);
        perfil.setCstPis(null);
        perfil.setCstCofins(null);

        assertThat(camposComErro(perfil)).contains("ncm", "origem", "cfopEstadual", "cfopInterestadual",
                "csosn", "unidade", "cstPis", "cstCofins");
    }

    @Test
    void cfopDoMesmoEstadoPrecisaComecarCom5() {
        InformacaoFiscal perfil = padraoShopee();
        perfil.setCfopEstadual(new Cfop(6102L, "Venda interestadual", null));

        Set<ConstraintViolation<InformacaoFiscal>> violacoes = validator.validate(perfil);

        assertThat(violacoes).extracting(ConstraintViolation::getMessage)
                .contains("O CFOP de venda no mesmo estado deve começar com 5");
    }

    @Test
    void cfopDeOutrosEstadosPrecisaComecarCom6() {
        InformacaoFiscal perfil = padraoShopee();
        perfil.setCfopInterestadual(new Cfop(5102L, "Venda estadual", null));

        assertThat(validator.validate(perfil)).extracting(ConstraintViolation::getMessage)
                .contains("O CFOP de venda para outros estados deve começar com 6");
    }

    @Test
    void imunidadeComNcmDeLivroEhAceita() {
        InformacaoFiscal perfil = padraoShopee();
        perfil.setCsosn(new Csosn(300L, "Imune", null));
        perfil.setNcm(new Ncm(49019900L, "Outros livros", null));

        assertThat(validator.validate(perfil)).isEmpty();
    }

    @Test
    void imunidadeComNcmQueNaoEhLivroEhRecusada() {
        InformacaoFiscal perfil = padraoShopee();
        perfil.setCsosn(new Csosn(300L, "Imune", null));
        perfil.setNcm(new Ncm(95030099L, "Outros brinquedos", null));

        assertThat(validator.validate(perfil)).extracting(ConstraintViolation::getMessage)
                .anyMatch(m -> m.contains("CSOSN 300"));
    }

    @Test
    void regrasDeCodigoNaoAcusamQuandoOCampoEstaVazio() {
        // O campo vazio já tem a própria mensagem de obrigatório; a regra de código não repete o erro
        InformacaoFiscal perfil = padraoShopee();
        perfil.setCfopEstadual(null);
        perfil.setCsosn(null);

        assertThat(validator.validate(perfil)).extracting(ConstraintViolation::getMessage)
                .doesNotContain("O CFOP de venda no mesmo estado deve começar com 5")
                .noneMatch(m -> m.contains("CSOSN 300"));
    }
}
