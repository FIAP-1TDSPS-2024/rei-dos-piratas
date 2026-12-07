package br.com.fiap.rei_dos_piratas.domain.entity;

import br.com.fiap.rei_dos_piratas.domain.Enum.TipoEmailEnum;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class EmailValidacaoTest {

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

    private Funcionario destinatario() {
        return new Funcionario("nami", 3L, "Nami Navegadora", "nami@exemplo.com", "senha-forte",
                true, LocalDate.of(2026, 1, 1), null, null, BigDecimal.TEN);
    }

    private Email email(Usuario destinatario, String endereco, TipoEmailEnum tipo, String assunto, String texto) {
        return new Email(null, destinatario, endereco, tipo, assunto, texto, false, null, null);
    }

    private Set<String> camposInvalidos(Email email) {
        return validator.validate(email).stream()
                .map(v -> v.getPropertyPath().toString())
                .collect(Collectors.toSet());
    }

    @Test
    void emailValidoNaoTemViolacoes() {
        Email valido = email(destinatario(), "nami@exemplo.com", TipoEmailEnum.NOTA_FISCAL, "Sua nota fiscal", "Segue a nota.");

        assertThat(validator.validate(valido)).isEmpty();
    }

    @Test
    void destinatarioEObrigatorio() {
        assertThat(camposInvalidos(email(null, "nami@exemplo.com", TipoEmailEnum.NOTA_FISCAL, "Assunto", "Texto")))
                .containsExactly("destinatario");
    }

    @Test
    void enderecoDeDestinoEObrigatorio() {
        assertThat(camposInvalidos(email(destinatario(), " ", TipoEmailEnum.NOTA_FISCAL, "Assunto", "Texto")))
                .contains("enderecoDestino");
    }

    @Test
    void enderecoDeDestinoPrecisaSerUmEmailValido() {
        assertThat(camposInvalidos(email(destinatario(), "nao-e-email", TipoEmailEnum.NOTA_FISCAL, "Assunto", "Texto")))
                .containsExactly("enderecoDestino");
    }

    @Test
    void tipoEObrigatorio() {
        assertThat(camposInvalidos(email(destinatario(), "nami@exemplo.com", null, "Assunto", "Texto")))
                .containsExactly("tipo");
    }

    @Test
    void assuntoEObrigatorio() {
        assertThat(camposInvalidos(email(destinatario(), "nami@exemplo.com", TipoEmailEnum.NOTA_FISCAL, " ", "Texto")))
                .containsExactly("assunto");
    }

    @Test
    void assuntoTemNoMaximo150Caracteres() {
        assertThat(camposInvalidos(email(destinatario(), "nami@exemplo.com", TipoEmailEnum.NOTA_FISCAL, "a".repeat(151), "Texto")))
                .containsExactly("assunto");
        assertThat(camposInvalidos(email(destinatario(), "nami@exemplo.com", TipoEmailEnum.NOTA_FISCAL, "a".repeat(150), "Texto")))
                .isEmpty();
    }

    @Test
    void textoEObrigatorio() {
        assertThat(camposInvalidos(email(destinatario(), "nami@exemplo.com", TipoEmailEnum.NOTA_FISCAL, "Assunto", null)))
                .containsExactly("texto");
    }

    @Test
    void mensagemDeEnderecoInvalidoNaoExpoeOValorInformado() {
        var violacoes = validator.validate(email(destinatario(), "segredo@@x", TipoEmailEnum.NOTA_FISCAL, "Assunto", "Texto"));

        assertThat(violacoes).isNotEmpty();
        assertThat(violacoes).extracting(ConstraintViolation::getMessage).noneMatch(m -> m.contains("segredo"));
    }
}
