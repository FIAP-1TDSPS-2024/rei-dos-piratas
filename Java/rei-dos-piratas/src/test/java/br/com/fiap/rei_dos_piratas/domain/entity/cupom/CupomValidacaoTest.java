package br.com.fiap.rei_dos_piratas.domain.entity.cupom;

import br.com.fiap.rei_dos_piratas.domain.Enum.TipoDescontoEnum;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Set;
import java.util.stream.Collectors;

import static br.com.fiap.rei_dos_piratas.domain.entity.cupom.CupomFixture.AGORA;
import static br.com.fiap.rei_dos_piratas.domain.entity.cupom.CupomFixture.cupom;
import static org.assertj.core.api.Assertions.assertThat;

class CupomValidacaoTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void criarValidator() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void fecharValidator() {
        factory.close();
    }

    private Set<String> mensagens(Cupom cupom) {
        return validator.validate(cupom).stream().map(ConstraintViolation::getMessage).collect(Collectors.toSet());
    }

    @Test
    void cupomValidoNaoTemViolacoes() {
        assertThat(mensagens(cupom().build())).isEmpty();
    }

    @Test
    void codigoEObrigatorio() {
        assertThat(mensagens(cupom().codigo("  ").build())).contains("O código do cupom é obrigatório");
    }

    @Test
    void codigoSoAceitaLetrasNumerosHifenESublinhado() {
        assertThat(mensagens(cupom().codigo("BEMVINDO!").build()))
                .contains("O código do cupom deve ter de 3 a 40 letras, números, hífen ou sublinhado");
    }

    @Test
    void codigoPrecisaDeAoMenosTresCaracteres() {
        assertThat(mensagens(cupom().codigo("AB").build()))
                .contains("O código do cupom deve ter de 3 a 40 letras, números, hífen ou sublinhado");
    }

    @Test
    void descricaoTemNoMaximo200Caracteres() {
        assertThat(mensagens(cupom().descricao("a".repeat(201)).build()))
                .contains("A descrição do cupom deve ter até 200 caracteres");
    }

    @Test
    void alvoEObrigatorio() {
        assertThat(mensagens(cupom().alvo(null).build())).contains("Informe se o desconto é nos itens ou no frete");
    }

    @Test
    void tipoDoDescontoEObrigatorio() {
        assertThat(mensagens(cupom().tipoDesconto(null).build()))
                .contains("Informe se o desconto é percentual ou em valor fixo");
    }

    @Test
    void valorEObrigatorio() {
        assertThat(mensagens(cupom().valor(null).build())).contains("O valor do desconto é obrigatório");
    }

    @Test
    void valorPrecisaSerPositivo() {
        assertThat(mensagens(cupom().valor(BigDecimal.ZERO).build()))
                .contains("O valor do desconto deve ser maior que zero");
    }

    @Test
    void percentualNaoPassaDe100() {
        assertThat(mensagens(cupom().valor(new BigDecimal("100.01")).build()))
                .contains("O desconto percentual deve ser de até 100%");
        assertThat(mensagens(cupom().valor(new BigDecimal("100")).build())).isEmpty();
    }

    @Test
    void valorFixoPodePassarDe100() {
        assertThat(mensagens(cupom().tipoDesconto(TipoDescontoEnum.VALOR_FIXO).valor(new BigDecimal("150.00"))
                .build())).isEmpty();
    }

    @Test
    void tetoSoValeParaCupomPercentual() {
        assertThat(mensagens(cupom().tipoDesconto(TipoDescontoEnum.VALOR_FIXO).valor(new BigDecimal("10.00"))
                .valorMaximoDesconto(new BigDecimal("5.00")).build()))
                .contains("O teto de desconto só vale para cupom percentual");
    }

    @Test
    void tetoPrecisaSerPositivo() {
        assertThat(mensagens(cupom().valorMaximoDesconto(BigDecimal.ZERO).build()))
                .contains("O teto de desconto deve ser maior que zero");
    }

    @Test
    void validadeEObrigatoria() {
        assertThat(mensagens(cupom().validoDe(null).validoAte(null).build()))
                .contains("O início da validade é obrigatório", "O fim da validade é obrigatório");
    }

    @Test
    void fimDaValidadeDepoisDoInicio() {
        assertThat(mensagens(cupom().validoDe(AGORA).validoAte(AGORA).build()))
                .contains("O fim da validade deve ser depois do início");
    }

    @Test
    void limiteDeUsosPrecisaSerPositivo() {
        assertThat(mensagens(cupom().limiteUsos(0).build())).contains("O limite de usos deve ser pelo menos 1");
    }

    @Test
    void limiteDeUsosPorClientePrecisaSerPositivo() {
        assertThat(mensagens(cupom().limiteUsosPorCliente(0).build()))
                .contains("O limite de usos por cliente deve ser pelo menos 1");
    }

    @Test
    void usosNaoPassamDoLimite() {
        assertThat(mensagens(cupom().limiteUsos(3).usos(4).build()))
                .contains("Os usos do cupom não podem passar do limite");
    }

    @Test
    void funcionarioQueCriouEObrigatorio() {
        assertThat(mensagens(cupom().funcionarioId(null).build()))
                .contains("O funcionário que criou o cupom é obrigatório");
    }

    @Test
    void dataDeCriacaoEObrigatoria() {
        assertThat(mensagens(cupom().criadoEm(null).build())).contains("A data de criação do cupom é obrigatória");
    }
}
